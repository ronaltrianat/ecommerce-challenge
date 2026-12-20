package com.thomasgreg.ecommerce.orders.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.thomasgreg.ecommerce.catalog.api.ProductLookup;
import com.thomasgreg.ecommerce.catalog.api.ProductView;
import com.thomasgreg.ecommerce.inventory.api.StockLine;
import com.thomasgreg.ecommerce.inventory.api.StockReservation;
import com.thomasgreg.ecommerce.orders.application.OrderViews.ItemView;
import com.thomasgreg.ecommerce.orders.application.OrderViews.OrderView;
import com.thomasgreg.ecommerce.orders.application.OrderViews.PlacedOrder;
import com.thomasgreg.ecommerce.orders.application.OrderViews.QuoteView;
import com.thomasgreg.ecommerce.orders.domain.Order;
import com.thomasgreg.ecommerce.orders.domain.OrderItem;
import com.thomasgreg.ecommerce.orders.domain.OrderRepository;
import com.thomasgreg.ecommerce.orders.domain.OrderStatus;
import com.thomasgreg.ecommerce.orders.domain.OrderType;
import com.thomasgreg.ecommerce.promotions.api.OrderKind;
import com.thomasgreg.ecommerce.promotions.api.PricingResult;
import com.thomasgreg.ecommerce.promotions.api.PricingService;
import com.thomasgreg.ecommerce.promotions.api.RecentOrdersCounter;
import com.thomasgreg.ecommerce.shared.AuditEvent;
import com.thomasgreg.ecommerce.shared.BusinessRuleException;

/**
 * Places orders. The whole operation is one database transaction: pricing, the order rows and the stock
 * decrement commit together or not at all. Idempotency: the same Idempotency-Key from the same customer
 * returns the original order instead of creating (and charging stock for) a second one.
 */
@Service
public class OrderPlacementService {

	private final OrderRepository orders;
	private final ProductLookup products;
	private final PricingService pricing;
	private final StockReservation stock;
	private final RandomBasketPlanner planner;
	private final ApplicationEventPublisher events;
	private final Clock clock;
	private final TransactionTemplate tx;
	private final TransactionTemplate readOnlyTx;

	OrderPlacementService(OrderRepository orders, ProductLookup products, PricingService pricing, StockReservation stock,
			RandomBasketPlanner planner, ApplicationEventPublisher events, Clock clock, TransactionTemplate tx) {
		this.orders = orders;
		this.products = products;
		this.pricing = pricing;
		this.stock = stock;
		this.planner = planner;
		this.events = events;
		this.clock = clock;
		this.tx = tx;
		this.readOnlyTx = new TransactionTemplate(tx.getTransactionManager());
		this.readOnlyTx.setReadOnly(true);
	}

	/** Deliberately not @Transactional: transactions are opened explicitly so a duplicate-key race can be retried outside. */
	public PlacedOrder place(PlaceOrderCommand command) {
		List<OrderLine> merged = merge(command.lines());
		String hash = RequestHasher.hash(command, merged);

		Optional<PlacedOrder> previous = readOnlyTx.execute(s -> replay(command, hash));
		if (previous.isPresent()) {
			return previous.get();
		}
		try {
			return tx.execute(s -> create(command, merged, hash));
		}
		catch (DataIntegrityViolationException possibleRace) {
			// Two identical requests raced: the unique index on (customer, key) let only one commit.
			// The loser's transaction is already rolled back (stock included); it now returns the winner's order.
			return readOnlyTx.execute(s -> replay(command, hash)).orElseThrow(() -> possibleRace);
		}
	}

	/** Prices a basket without saving anything and without touching stock. */
	public QuoteView quote(long customerId, List<OrderLine> lines) {
		List<OrderLine> merged = merge(lines);
		return readOnlyTx.execute(s -> {
			Map<Long, ProductView> byId = loadProducts(merged);
			PricingResult price = priceOf(customerId, OrderKind.STANDARD, clock.instant(), subtotal(merged, byId));
			return new QuoteView(itemViews(merged, byId), price);
		});
	}

	private Optional<PlacedOrder> replay(PlaceOrderCommand command, String hash) {
		return orders.findByCustomerIdAndIdempotencyKey(command.customerId(), command.idempotencyKey()).map(existing -> {
			if (!existing.getRequestHash().equals(hash)) {
				throw new BusinessRuleException("idempotency_key_reused",
						"This Idempotency-Key was already used for a different request.");
			}
			return new PlacedOrder(OrderView.from(existing), true);
		});
	}

	private PlacedOrder create(PlaceOrderCommand command, List<OrderLine> requested, String hash) {
		Instant now = clock.instant(); // read once: the window check and created_at use the same instant
		List<OrderLine> lines = command.type() == OrderType.RANDOM ? drawRandomBasket(command.randomItemCount()) : requested;
		Map<Long, ProductView> byId = loadProducts(lines);
		BigDecimal subtotal = subtotal(lines, byId);
		OrderKind kind = command.type() == OrderType.RANDOM ? OrderKind.RANDOM : OrderKind.STANDARD;
		PricingResult price = priceOf(command.customerId(), kind, now, subtotal);

		List<OrderItem> items = lines.stream().map(l -> {
			ProductView p = byId.get(l.productId());
			return new OrderItem(p.id(), p.sku(), p.name(), p.price(), l.quantity());
		}).toList();
		Order order = orders.saveAndFlush(
				Order.place(command.customerId(), command.type(), now, price, command.idempotencyKey(), hash, items));

		stock.reserve(lines.stream().map(l -> new StockLine(l.productId(), l.quantity())).toList(), order.getId());
		events.publishEvent(AuditEvent.of("ORDER_PLACED", "Order", order.getId(), placedDetails(order)));
		return new PlacedOrder(OrderView.from(order), false);
	}

	private List<OrderLine> drawRandomBasket(int itemCount) {
		List<StockLine> picked = planner.plan(itemCount, stock.availableProducts());
		if (picked.isEmpty()) {
			throw new BusinessRuleException("no_products_available", "There are no products in stock to build a random order.");
		}
		return picked.stream().map(l -> new OrderLine(l.productId(), l.quantity())).toList();
	}

	private PricingResult priceOf(long customerId, OrderKind kind, Instant now, BigDecimal subtotal) {
		RecentOrdersCounter counter = (from, to) -> orders
			.countByCustomerIdAndStatusNotAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(customerId, OrderStatus.CANCELLED, from, to);
		return pricing.price(subtotal, kind, now, counter);
	}

	/** Same product listed twice becomes one line, so the stored order and its hash do not depend on how it was typed. */
	static List<OrderLine> merge(List<OrderLine> lines) {
		Map<Long, Integer> byProduct = new LinkedHashMap<>();
		lines.forEach(l -> byProduct.merge(l.productId(), l.quantity(), Integer::sum));
		List<OrderLine> merged = new ArrayList<>();
		byProduct.forEach((id, qty) -> merged.add(new OrderLine(id, qty)));
		merged.sort(Comparator.comparingLong(OrderLine::productId));
		return merged;
	}

	private Map<Long, ProductView> loadProducts(List<OrderLine> lines) {
		Map<Long, ProductView> byId = products.findByIds(lines.stream().map(OrderLine::productId).toList()).stream()
			.collect(Collectors.toMap(ProductView::id, p -> p));
		List<Long> unavailable = lines.stream().map(OrderLine::productId)
			.filter(id -> !byId.containsKey(id) || !byId.get(id).active()).toList();
		if (!unavailable.isEmpty()) {
			throw new BusinessRuleException("product_unavailable", "These products do not exist or are not active: " + unavailable);
		}
		return byId;
	}

	private static BigDecimal subtotal(List<OrderLine> lines, Map<Long, ProductView> byId) {
		return lines.stream().map(l -> byId.get(l.productId()).price().multiply(BigDecimal.valueOf(l.quantity())))
			.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private static List<ItemView> itemViews(List<OrderLine> lines, Map<Long, ProductView> byId) {
		return lines.stream().map(l -> {
			ProductView p = byId.get(l.productId());
			return new ItemView(p.id(), p.sku(), p.name(), p.price(), l.quantity(), p.price().multiply(BigDecimal.valueOf(l.quantity())));
		}).toList();
	}

	private static Map<String, Object> placedDetails(Order o) {
		Map<String, Object> d = new LinkedHashMap<>();
		d.put("customerId", o.getCustomerId());
		d.put("type", o.getType().name());
		d.put("items", o.getItems().size());
		d.put("subtotal", o.getSubtotal());
		d.put("discountTotal", o.getDiscountTotal());
		d.put("total", o.getTotal());
		d.put("promotionId", o.getPromotionId());
		d.put("frequentCustomer", o.isFrequentCustomer());
		return d;
	}

}
