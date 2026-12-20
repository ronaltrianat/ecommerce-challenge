package com.thomasgreg.ecommerce.promotions.domain.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import com.thomasgreg.ecommerce.promotions.api.AppliedDiscount;
import com.thomasgreg.ecommerce.promotions.api.PricingResult;

/**
 * Computes the price of an order. Rounding happens exactly once, on the order-level discount (HALF_UP,
 * 2 decimals), so the total is never off by a cent because of per-line rounding. The per-rule amounts in
 * the breakdown are adjusted so they always add up to that single discount.
 */
public final class DiscountEngine {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private final List<DiscountRule> rules;
	private final StackingPolicy policy;

	public DiscountEngine(List<DiscountRule> rules, StackingPolicy policy) {
		this.rules = List.copyOf(rules);
		this.policy = policy;
	}

	/** The challenge rules with the default stacking policy. */
	public static DiscountEngine standard() {
		return new DiscountEngine(List.of(new RangeBaseRule(), new RandomOrderRule(), new FrequentCustomerRule()),
				new HighestBasePlusAdditivePolicy());
	}

	public PricingResult calculate(DiscountContext context) {
		BigDecimal subtotal = context.subtotal().setScale(2, RoundingMode.HALF_UP);
		Long promotionId = context.terms() == null ? null : context.terms().id();
		List<DiscountComponent> proposed = rules.stream().flatMap(r -> r.evaluate(context).stream()).toList();
		if (proposed.isEmpty() || subtotal.signum() == 0) {
			return new PricingResult(subtotal, BigDecimal.ZERO.setScale(2), subtotal, BigDecimal.ZERO.setScale(2),
					promotionId, context.frequentCustomer(), List.of());
		}
		StackingPolicy.Stacked stacked = policy.resolve(proposed);
		BigDecimal discount = percentOf(subtotal, stacked.totalPercent());
		return new PricingResult(subtotal, discount, subtotal.subtract(discount), stacked.totalPercent(), promotionId,
				context.frequentCustomer(), breakdown(subtotal, discount, stacked.applied()));
	}

	private static List<AppliedDiscount> breakdown(BigDecimal subtotal, BigDecimal discount, List<DiscountComponent> applied) {
		List<AppliedDiscount> result = new ArrayList<>();
		BigDecimal allocated = BigDecimal.ZERO;
		for (int i = 0; i < applied.size(); i++) {
			DiscountComponent c = applied.get(i);
			boolean last = i == applied.size() - 1;
			// The last line takes the remainder so the breakdown always sums to the order discount.
			BigDecimal amount = last ? discount.subtract(allocated) : percentOf(subtotal, c.percent());
			allocated = allocated.add(amount);
			result.add(new AppliedDiscount(c.ruleCode(), c.percent(), amount));
		}
		return result;
	}

	private static BigDecimal percentOf(BigDecimal amount, BigDecimal percent) {
		return amount.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
	}

}
