package com.thomasgreg.ecommerce.inventory.api;

import java.util.List;

/** Public contract of the inventory module, used by orders. Both methods must run inside the caller's transaction. */
public interface StockReservation {

	/** Takes stock for an order. All lines succeed or the exception rolls the whole transaction back. */
	void reserve(List<StockLine> lines, long orderId);

	/** Gives stock back (order cancelled). */
	void release(List<StockLine> lines, long orderId);

	/** Active products with stock greater than zero, ordered by id. */
	List<AvailableProduct> availableProducts();

}
