package com.thomasgreg.ecommerce.orders.application;

import java.time.Instant;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.thomasgreg.ecommerce.inventory.api.StockLine;
import com.thomasgreg.ecommerce.inventory.api.StockReservation;
import com.thomasgreg.ecommerce.orders.application.OrderViews.OrderSummary;
import com.thomasgreg.ecommerce.orders.application.OrderViews.OrderView;
import com.thomasgreg.ecommerce.orders.domain.Order;
import com.thomasgreg.ecommerce.orders.domain.OrderRepository;
import com.thomasgreg.ecommerce.orders.domain.OrderSpecifications;
import com.thomasgreg.ecommerce.orders.domain.OrderStatus;
import com.thomasgreg.ecommerce.shared.AuditEvent;
import com.thomasgreg.ecommerce.shared.ConflictException;
import com.thomasgreg.ecommerce.shared.CurrentUser;
import com.thomasgreg.ecommerce.shared.CurrentUser.Actor;
import com.thomasgreg.ecommerce.shared.NotFoundException;

/** Reading and cancelling orders. Customers only ever see their own; to anyone else an order looks absent. */
@Service
public class OrderService {

	private final OrderRepository orders;
	private final StockReservation stock;
	private final ApplicationEventPublisher events;

	OrderService(OrderRepository orders, StockReservation stock, ApplicationEventPublisher events) {
		this.orders = orders;
		this.stock = stock;
		this.events = events;
	}

	@Transactional(readOnly = true)
	public OrderView get(long id) {
		return OrderView.from(visible(id, CurrentUser.require()));
	}

	@Transactional(readOnly = true)
	public Page<OrderSummary> list(Long customerId, OrderStatus status, Instant from, Instant to, Pageable pageable) {
		Actor actor = CurrentUser.require();
		Long effectiveCustomer = actor.admin() ? customerId : Long.valueOf(actor.id());
		return orders.findAll(OrderSpecifications.matching(effectiveCustomer, status, from, to), pageable)
			.map(OrderSummary::from);
	}

	/**
	 * Cancels a PLACED order and gives its stock back, atomically. Two simultaneous cancellations cannot
	 * both succeed: the second one fails on the order's version and rolls back its stock release.
	 */
	@Transactional
	public OrderView cancel(long id) {
		Order order = visible(id, CurrentUser.require());
		if (order.getStatus() != OrderStatus.PLACED) {
			throw new ConflictException("order_not_cancellable", "Only placed orders can be cancelled.");
		}
		order.cancel();
		orders.saveAndFlush(order);
		stock.release(order.getItems().stream().map(i -> new StockLine(i.getProductId(), i.getQuantity())).toList(), order.getId());
		events.publishEvent(AuditEvent.of("ORDER_CANCELLED", "Order", order.getId(),
				Map.of("customerId", order.getCustomerId(), "total", order.getTotal())));
		return OrderView.from(order);
	}

	private Order visible(long id, Actor actor) {
		return orders.findById(id).filter(o -> actor.admin() || o.getCustomerId().equals(actor.id()))
			.orElseThrow(() -> new NotFoundException("order_not_found", "Order not found."));
	}

}
