package com.thomasgreg.ecommerce.promotions.api;

import java.math.BigDecimal;
import java.util.List;

/**
 * The price of an order after discounts.
 *
 * @param promotionId the promotion in force at that moment, or null if none
 * @param frequentCustomer whether the customer qualified as frequent (only evaluated when a promotion is in force)
 */
public record PricingResult(BigDecimal subtotal, BigDecimal discountTotal, BigDecimal total, BigDecimal effectivePercent,
		Long promotionId, boolean frequentCustomer, List<AppliedDiscount> discounts) {
}
