package com.thomasgreg.ecommerce.promotions.domain.pricing;

import java.math.BigDecimal;
import java.util.List;

/**
 * How several applicable components combine into one percentage. The statement of the challenge is
 * ambiguous about this, so the decision lives behind an interface and can be swapped in one line.
 */
public interface StackingPolicy {

	/** @param applied the components that count (a subset of the input) @param totalPercent the combined percent, 0..100 */
	record Stacked(List<DiscountComponent> applied, BigDecimal totalPercent) {
	}

	Stacked resolve(List<DiscountComponent> components);

}
