package com.thomasgreg.ecommerce.promotions.api;

import java.math.BigDecimal;

/** One rule that contributed to the discount of an order. */
public record AppliedDiscount(String ruleCode, BigDecimal percent, BigDecimal amount) {
}
