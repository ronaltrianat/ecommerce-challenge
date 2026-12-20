package com.thomasgreg.ecommerce.inventory.application;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.thomasgreg.ecommerce.catalog.api.ProductCreated;
import com.thomasgreg.ecommerce.inventory.api.AvailableProduct;
import com.thomasgreg.ecommerce.inventory.api.InsufficientStockException;
import com.thomasgreg.ecommerce.inventory.api.StockLine;
import com.thomasgreg.ecommerce.inventory.api.StockReservation;
import com.thomasgreg.ecommerce.shared.AuditEvent;
import com.thomasgreg.ecommerce.shared.ConflictException;
import com.thomasgreg.ecommerce.shared.CurrentUser;
import com.thomasgreg.ecommerce.shared.Jdbc;
import com.thomasgreg.ecommerce.shared.NotFoundException;

/**
 * Stock changes are single conditional UPDATE statements. The row lock taken by the UPDATE serialises
 * concurrent buyers, and the WHERE clause makes overselling impossible without long locks or retries.
 * Every change leaves a movement row (kardex) with the resulting quantity.
 */
@Service
class InventoryService implements StockReservation, InventoryAdmin {

	private final JdbcClient jdbc;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	InventoryService(JdbcClient jdbc, ApplicationEventPublisher events, Clock clock) {
		this.jdbc = jdbc;
		this.events = events;
		this.clock = clock;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void reserve(List<StockLine> lines, long orderId) {
		// Always lock rows in the same order (by product id) so two orders can never deadlock each other.
		for (StockLine line : sorted(lines)) {
			Integer remaining = jdbc.sql("""
					UPDATE inventory SET quantity_on_hand = quantity_on_hand - :qty, updated_at = :now
					WHERE product_id = :id AND quantity_on_hand >= :qty
					RETURNING quantity_on_hand""")
				.param("qty", line.quantity()).param("id", line.productId()).param("now", Jdbc.ts(clock.instant()))
				.query(Integer.class).optional().orElseThrow(() -> new InsufficientStockException(line.productId()));
			movement(line.productId(), -line.quantity(), "ORDER", orderId, remaining);
		}
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void release(List<StockLine> lines, long orderId) {
		for (StockLine line : sorted(lines)) {
			Integer remaining = jdbc.sql("""
					UPDATE inventory SET quantity_on_hand = quantity_on_hand + :qty, updated_at = :now
					WHERE product_id = :id RETURNING quantity_on_hand""")
				.param("qty", line.quantity()).param("id", line.productId()).param("now", Jdbc.ts(clock.instant()))
				.query(Integer.class).optional().orElseThrow(() -> new NotFoundException("stock_not_found", "No stock record for product " + line.productId() + "."));
			movement(line.productId(), line.quantity(), "CANCEL", orderId, remaining);
		}
	}

	@Override
	@Transactional(readOnly = true)
	public List<AvailableProduct> availableProducts() {
		return jdbc.sql("""
				SELECT i.product_id, i.quantity_on_hand
				FROM inventory i JOIN product p ON p.id = i.product_id
				WHERE p.active AND i.quantity_on_hand > 0
				ORDER BY i.product_id""")
			.query((rs, n) -> new AvailableProduct(rs.getLong(1), rs.getInt(2))).list();
	}

	/** Manual correction by an admin (physical count, damaged goods...). Never allowed to go below zero. */
	@Override
	@Transactional
	public int adjust(long productId, int delta, String note) {
		try {
			jdbc.sql("INSERT INTO inventory (product_id, quantity_on_hand) VALUES (:id, 0) ON CONFLICT (product_id) DO NOTHING")
				.param("id", productId).update();
		}
		catch (DataIntegrityViolationException noSuchProduct) {
			throw new NotFoundException("product_not_found", "Product not found.");
		}
		Integer remaining = jdbc.sql("""
				UPDATE inventory SET quantity_on_hand = quantity_on_hand + :delta, updated_at = :now
				WHERE product_id = :id AND quantity_on_hand + :delta >= 0
				RETURNING quantity_on_hand""")
			.param("delta", delta).param("id", productId).param("now", Jdbc.ts(clock.instant()))
			.query(Integer.class).optional()
			.orElseThrow(() -> new ConflictException("insufficient_stock", "The adjustment would leave negative stock."));
		movement(productId, delta, "ADJUSTMENT", null, remaining);
		events.publishEvent(AuditEvent.of("STOCK_ADJUSTED", "Inventory", productId,
				Map.of("delta", delta, "resultingQty", remaining, "note", note == null ? "" : note)));
		return remaining;
	}

	/** The catalog announces a new product; its stock row is created in the same transaction. */
	@EventListener
	void onProductCreated(ProductCreated event) {
		jdbc.sql("INSERT INTO inventory (product_id, quantity_on_hand) VALUES (:id, :qty)")
			.param("id", event.productId()).param("qty", event.initialStock()).update();
		if (event.initialStock() > 0) {
			movement(event.productId(), event.initialStock(), "INITIAL", null, event.initialStock());
		}
	}

	private void movement(long productId, int delta, String reason, Long orderId, int resulting) {
		jdbc.sql("""
				INSERT INTO inventory_movement (product_id, delta, reason, order_id, actor_id, resulting_qty, created_at)
				VALUES (:p, :d, :r, :o, :a, :q, :t)""")
			.param("p", productId).param("d", delta).param("r", reason).param("o", orderId)
			.param("a", CurrentUser.get().map(CurrentUser.Actor::id).orElse(null)).param("q", resulting)
			.param("t", Jdbc.ts(clock.instant())).update();
	}

	private static List<StockLine> sorted(List<StockLine> lines) {
		return lines.stream().sorted(Comparator.comparingLong(StockLine::productId)).toList();
	}

}
