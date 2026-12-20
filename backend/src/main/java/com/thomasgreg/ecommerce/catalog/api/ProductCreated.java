package com.thomasgreg.ecommerce.catalog.api;

/**
 * Published inside the transaction that creates a product. The inventory module reacts by creating the
 * stock row, so catalog does not need to know about inventory (no dependency cycle).
 */
public record ProductCreated(long productId, int initialStock) {
}
