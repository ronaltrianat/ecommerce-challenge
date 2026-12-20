package com.thomasgreg.ecommerce.inventory.api;

/** A quantity of one product to take from, or give back to, the stock. */
public record StockLine(long productId, int quantity) {
}
