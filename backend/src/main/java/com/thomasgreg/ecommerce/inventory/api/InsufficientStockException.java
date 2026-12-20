package com.thomasgreg.ecommerce.inventory.api;

import com.thomasgreg.ecommerce.shared.ConflictException;

/** 409: the requested quantity is not available. Raised before the stock can go negative. */
public class InsufficientStockException extends ConflictException {

	private final long productId;

	public InsufficientStockException(long productId) {
		super("insufficient_stock", "Not enough stock for product " + productId + ".");
		this.productId = productId;
	}

	public long productId() {
		return productId;
	}

}
