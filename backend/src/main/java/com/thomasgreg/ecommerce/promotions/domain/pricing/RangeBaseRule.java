package com.thomasgreg.ecommerce.promotions.domain.pricing;

import java.util.Optional;

/** Orders placed inside the promotion window get the base discount (10 % by default). */
public final class RangeBaseRule implements DiscountRule {

	public static final String CODE = "RANGE_BASE";

	@Override
	public Optional<DiscountComponent> evaluate(DiscountContext c) {
		if (!c.inWindow() || c.terms().basePct().signum() <= 0) {
			return Optional.empty();
		}
		return Optional.of(new DiscountComponent(CODE, c.terms().basePct(), DiscountComponent.Group.BASE));
	}

}
