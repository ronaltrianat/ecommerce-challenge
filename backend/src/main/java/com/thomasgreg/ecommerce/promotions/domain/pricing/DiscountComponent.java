package com.thomasgreg.ecommerce.promotions.domain.pricing;

import java.math.BigDecimal;

/** A percentage proposed by one rule. BASE components compete; ADDITIVE ones are added on top. */
public record DiscountComponent(String ruleCode, BigDecimal percent, Group group) {

	public enum Group {
		BASE, ADDITIVE
	}

}
