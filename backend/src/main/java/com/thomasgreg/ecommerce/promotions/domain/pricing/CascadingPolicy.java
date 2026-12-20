package com.thomasgreg.ecommerce.promotions.domain.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;

import java.util.List;

/**
 * Alternative reading of the statement: the bonus applies to the price left by the main discount instead of
 * adding points. The base alternatives still compete (the 50 % still replaces the 10 %), so 50 % then 5 %
 * leaves 47.5 % of the price: 52.5 % off instead of 55 %. Not the default; it shows that changing the
 * interpretation means swapping one class.
 */
public final class CascadingPolicy implements StackingPolicy {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private final StackingPolicy selection = new HighestBasePlusAdditivePolicy();

	@Override
	public Stacked resolve(List<DiscountComponent> components) {
		List<DiscountComponent> applied = selection.resolve(components).applied();
		BigDecimal remaining = HUNDRED;
		for (DiscountComponent c : applied) {
			remaining = remaining.multiply(HUNDRED.subtract(c.percent())).divide(HUNDRED, 6, RoundingMode.HALF_UP);
		}
		return new Stacked(applied, HUNDRED.subtract(remaining).setScale(2, RoundingMode.HALF_UP));
	}

}
