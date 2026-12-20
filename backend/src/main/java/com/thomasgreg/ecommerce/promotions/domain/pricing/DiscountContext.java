package com.thomasgreg.ecommerce.promotions.domain.pricing;

import java.math.BigDecimal;
import java.time.Instant;

import com.thomasgreg.ecommerce.promotions.api.OrderKind;
import com.thomasgreg.ecommerce.promotions.api.PromotionTerms;

/** Everything a rule needs to decide. {@code terms} is null when no promotion exists. */
public record DiscountContext(BigDecimal subtotal, OrderKind kind, Instant now, PromotionTerms terms,
		boolean frequentCustomer) {

	/** True only if a promotion exists and {@code now} falls inside its window. */
	public boolean inWindow() {
		return terms != null && terms.contains(now);
	}

}
