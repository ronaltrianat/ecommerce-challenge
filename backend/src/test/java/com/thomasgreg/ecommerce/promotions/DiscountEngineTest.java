package com.thomasgreg.ecommerce.promotions;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.thomasgreg.ecommerce.promotions.api.AppliedDiscount;
import com.thomasgreg.ecommerce.promotions.api.OrderKind;
import com.thomasgreg.ecommerce.promotions.api.PricingResult;
import com.thomasgreg.ecommerce.promotions.api.PromotionTerms;
import com.thomasgreg.ecommerce.promotions.domain.pricing.CascadingPolicy;
import com.thomasgreg.ecommerce.promotions.domain.pricing.DiscountContext;
import com.thomasgreg.ecommerce.promotions.domain.pricing.DiscountEngine;
import com.thomasgreg.ecommerce.promotions.domain.pricing.FrequentCustomerRule;
import com.thomasgreg.ecommerce.promotions.domain.pricing.RandomOrderRule;
import com.thomasgreg.ecommerce.promotions.domain.pricing.RangeBaseRule;

/** Pure unit tests: no Spring, no database, no wall clock. The window is [2026-03-01T00:00Z, 2026-04-01T00:00Z). */
class DiscountEngineTest {

	private static final Instant STARTS = Instant.parse("2026-03-01T00:00:00Z");
	private static final Instant ENDS = Instant.parse("2026-04-01T00:00:00Z");
	private static final Instant INSIDE = Instant.parse("2026-03-15T12:00:00Z");

	private static final PromotionTerms TERMS = new PromotionTerms(7L, STARTS, ENDS, bd("10"), bd("50"), bd("5"), 3, 90);

	private final DiscountEngine engine = DiscountEngine.standard();

	private static BigDecimal bd(String v) {
		return new BigDecimal(v);
	}

	private PricingResult price(String subtotal, OrderKind kind, Instant now, boolean frequent) {
		return engine.calculate(new DiscountContext(bd(subtotal), kind, now, TERMS, frequent));
	}

	/** subtotal, kind, frequent, expected percent, expected discount, expected total */
	@ParameterizedTest(name = "{0} {1} frequent={2} -> {3}% discount {4} total {5}")
	@CsvSource({
			"100.00, STANDARD, false, 10.00, 10.00, 90.00",
			"100.00, RANDOM,   false, 50.00, 50.00, 50.00",
			"100.00, STANDARD, true,  15.00, 15.00, 85.00",
			"100.00, RANDOM,   true,  55.00, 55.00, 45.00",
			// rounding: only the order-level discount is rounded, HALF_UP to 2 decimals
			"33.33,  STANDARD, false, 10.00, 3.33,  30.00",
			"33.33,  RANDOM,   false, 50.00, 16.67, 16.66",
			"19.99,  STANDARD, true,  15.00, 3.00,  16.99",
			"10.01,  RANDOM,   true,  55.00, 5.51,  4.50",
			"0.05,   STANDARD, false, 10.00, 0.01,  0.04",
			"70.97,  STANDARD, false, 10.00, 7.10,  63.87"
	})
	void insideTheWindow(String subtotal, OrderKind kind, boolean frequent, String percent, String discount, String total) {
		PricingResult r = price(subtotal, kind, INSIDE, frequent);

		assertThat(r.effectivePercent()).isEqualByComparingTo(percent);
		assertThat(r.discountTotal()).isEqualByComparingTo(discount);
		assertThat(r.total()).isEqualByComparingTo(total);
		assertThat(r.promotionId()).isEqualTo(7L);
	}

	@Test
	void randomOrderReplacesTheBaseDiscountInsteadOfAddingToIt() {
		PricingResult r = price("100.00", OrderKind.RANDOM, INSIDE, false);

		assertThat(r.discounts()).extracting(AppliedDiscount::ruleCode).containsExactly(RandomOrderRule.CODE);
	}

	@Test
	void frequentCustomerBonusIsAdditiveAndListedSeparately() {
		PricingResult r = price("100.00", OrderKind.RANDOM, INSIDE, true);

		assertThat(r.discounts()).extracting(AppliedDiscount::ruleCode)
			.containsExactly(RandomOrderRule.CODE, FrequentCustomerRule.CODE);
		assertThat(r.discounts()).extracting(AppliedDiscount::percent).usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
			.containsExactly(bd("50"), bd("5"));
	}

	/** Window boundaries: start is inclusive, end is exclusive, one millisecond either side flips the result. */
	@ParameterizedTest(name = "{0} -> {1}% off")
	@CsvSource({
			"2026-03-01T00:00:00Z,     10.00",   // exactly at the start: inside
			"2026-02-28T23:59:59.999Z,  0.00",   // one millisecond before: outside
			"2026-03-31T23:59:59.999Z, 10.00",   // last millisecond: inside
			"2026-04-01T00:00:00Z,      0.00",   // exactly at the end: outside (half-open)
			"2026-04-01T00:00:00.001Z,  0.00"
	})
	void windowBoundaries(String moment, String expectedPercent) {
		PricingResult r = price("100.00", OrderKind.STANDARD, Instant.parse(moment), false);

		assertThat(r.effectivePercent()).isEqualByComparingTo(expectedPercent);
	}

	@Test
	void discountsOnlyApplyWhenTheOrderIsRegisteredInsideTheWindow() {
		// A random order and a frequent customer, but one second after the window closed: nothing applies.
		PricingResult r = price("100.00", OrderKind.RANDOM, ENDS.plusSeconds(1), true);

		assertThat(r.discountTotal()).isEqualByComparingTo("0.00");
		assertThat(r.total()).isEqualByComparingTo("100.00");
		assertThat(r.discounts()).isEmpty();
	}

	@Test
	void withoutAnyPromotionThePriceIsUnchanged() {
		PricingResult r = engine.calculate(new DiscountContext(bd("100.00"), OrderKind.RANDOM, INSIDE, null, true));

		assertThat(r.total()).isEqualByComparingTo("100.00");
		assertThat(r.promotionId()).isNull();
		assertThat(r.discounts()).isEmpty();
	}

	@Test
	void breakdownAlwaysAddsUpToTheOrderDiscount() {
		// 10.01 at 55 %: rule amounts rounded separately would be 5.01 + 0.50 = 5.51 here, but never rely on luck.
		for (String subtotal : List.of("10.01", "33.33", "19.99", "0.05", "999.99", "1234.56")) {
			PricingResult r = price(subtotal, OrderKind.RANDOM, INSIDE, true);

			BigDecimal sum = r.discounts().stream().map(AppliedDiscount::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
			assertThat(sum).as("breakdown for " + subtotal).isEqualByComparingTo(r.discountTotal());
			assertThat(r.subtotal().subtract(r.discountTotal())).isEqualByComparingTo(r.total());
		}
	}

	@Test
	void totalNeverGoesBelowZeroEvenWithAbsurdConfiguration() {
		PromotionTerms greedy = new PromotionTerms(1L, STARTS, ENDS, bd("100"), bd("100"), bd("50"), 1, 30);

		PricingResult r = engine.calculate(new DiscountContext(bd("80.00"), OrderKind.RANDOM, INSIDE, greedy, true));

		assertThat(r.effectivePercent()).isEqualByComparingTo("100");
		assertThat(r.total()).isEqualByComparingTo("0.00");
	}

	@Test
	void swappingTheStackingPolicyChangesTheReadingOfTheStatement() {
		// Cascading reading: 50 % then 5 % of what is left = 52.5 % off instead of 55 %.
		DiscountEngine cascading = new DiscountEngine(
				List.of(new RangeBaseRule(), new RandomOrderRule(), new FrequentCustomerRule()), new CascadingPolicy());

		PricingResult r = cascading.calculate(new DiscountContext(bd("100.00"), OrderKind.RANDOM, INSIDE, TERMS, true));

		assertThat(r.effectivePercent()).isEqualByComparingTo("52.50");
		assertThat(r.total()).isEqualByComparingTo("47.50");
	}

	@Test
	void zeroSubtotalCostsNothing() {
		PricingResult r = price("0.00", OrderKind.STANDARD, INSIDE, true);

		assertThat(r.total()).isEqualByComparingTo("0.00");
		assertThat(r.discounts()).isEmpty();
	}

}
