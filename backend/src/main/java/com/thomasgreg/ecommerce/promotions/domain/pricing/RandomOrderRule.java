package com.thomasgreg.ecommerce.promotions.domain.pricing;

import java.util.Optional;

import com.thomasgreg.ecommerce.promotions.api.OrderKind;

/**
 * "Pedido aleatorio" inside the window earns the larger discount (50 % by default). It competes with the
 * base rule in the same group, so it replaces the 10 % instead of stacking on it.
 */
public final class RandomOrderRule implements DiscountRule {

	public static final String CODE = "RANDOM_ORDER";

	@Override
	public Optional<DiscountComponent> evaluate(DiscountContext c) {
		if (c.kind() != OrderKind.RANDOM || !c.inWindow() || c.terms().randomPct().signum() <= 0) {
			return Optional.empty();
		}
		return Optional.of(new DiscountComponent(CODE, c.terms().randomPct(), DiscountComponent.Group.BASE));
	}

}
