package com.thomasgreg.ecommerce.catalog.api;

import java.math.BigDecimal;

/** What other modules may know about a product. */
public record ProductView(long id, String sku, String name, BigDecimal price, boolean active) {
}
