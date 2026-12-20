package com.thomasgreg.ecommerce.orders.application;

import java.util.List;
import java.util.UUID;

import com.thomasgreg.ecommerce.orders.domain.OrderType;

/**
 * Request to place an order. For STANDARD the customer lists the lines; for RANDOM only the number of
 * different products is given and the server picks them.
 */
public record PlaceOrderCommand(long customerId, UUID idempotencyKey, OrderType type, List<OrderLine> lines,
		int randomItemCount) {

	public static PlaceOrderCommand standard(long customerId, UUID key, List<OrderLine> lines) {
		return new PlaceOrderCommand(customerId, key, OrderType.STANDARD, lines, 0);
	}

	public static PlaceOrderCommand random(long customerId, UUID key, int itemCount) {
		return new PlaceOrderCommand(customerId, key, OrderType.RANDOM, List.of(), itemCount);
	}

}
