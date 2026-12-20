package com.thomasgreg.ecommerce.promotions.domain.pricing;

import java.util.Optional;

/** One commercial rule. Pure: no I/O, no clock, no Spring, so it can be tested with plain values. */
public interface DiscountRule {

	Optional<DiscountComponent> evaluate(DiscountContext context);

}
