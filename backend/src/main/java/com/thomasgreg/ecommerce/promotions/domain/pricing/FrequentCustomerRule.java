package com.thomasgreg.ecommerce.promotions.domain.pricing;

import java.util.Optional;

/** A frequent customer gets an additional bonus (5 points by default), also only inside the window. */
public final class FrequentCustomerRule implements DiscountRule {

	public static final String CODE = "FREQUENT_CUSTOMER";

	@Override
	public Optional<DiscountComponent> evaluate(DiscountContext c) {
		if (!c.frequentCustomer() || !c.inWindow() || c.terms().frequentBonusPct().signum() <= 0) {
			return Optional.empty();
		}
		return Optional.of(new DiscountComponent(CODE, c.terms().frequentBonusPct(), DiscountComponent.Group.ADDITIVE));
	}

}
