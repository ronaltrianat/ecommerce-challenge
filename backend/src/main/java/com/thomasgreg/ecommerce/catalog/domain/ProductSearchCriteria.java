package com.thomasgreg.ecommerce.catalog.domain;

import java.math.BigDecimal;
import java.time.Instant;

/** Every field is optional; the filters that are present are combined with AND. */
public record ProductSearchCriteria(String text, Long categoryId, BigDecimal minPrice, BigDecimal maxPrice, Boolean active,
		Instant createdFrom, Instant createdTo) {
}
