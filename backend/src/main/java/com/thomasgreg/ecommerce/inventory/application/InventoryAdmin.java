package com.thomasgreg.ecommerce.inventory.application;

/** Admin-facing stock operations (used by the web layer). */
public interface InventoryAdmin {

	/** Adds {@code delta} (positive or negative) to the stock and returns the resulting quantity. */
	int adjust(long productId, int delta, String note);

}
