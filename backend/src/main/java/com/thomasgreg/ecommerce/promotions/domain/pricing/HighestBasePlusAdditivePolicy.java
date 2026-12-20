package com.thomasgreg.ecommerce.promotions.domain.pricing;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Default policy: among BASE components only the largest counts (the 50 % replaces the 10 %), and every
 * ADDITIVE component adds percentage points on top (frequent customer: 10 + 5 = 15, or 50 + 5 = 55).
 * The total is capped at 100.
 */
public final class HighestBasePlusAdditivePolicy implements StackingPolicy {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	@Override
	public Stacked resolve(List<DiscountComponent> components) {
		List<DiscountComponent> applied = new ArrayList<>();
		components.stream().filter(c -> c.group() == DiscountComponent.Group.BASE)
			.max(Comparator.comparing(DiscountComponent::percent)).ifPresent(applied::add);
		components.stream().filter(c -> c.group() == DiscountComponent.Group.ADDITIVE).forEach(applied::add);
		BigDecimal total = applied.stream().map(DiscountComponent::percent).reduce(BigDecimal.ZERO, BigDecimal::add);
		return new Stacked(List.copyOf(applied), total.min(HUNDRED));
	}

}
