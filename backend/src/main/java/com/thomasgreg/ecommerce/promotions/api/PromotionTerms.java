package com.thomasgreg.ecommerce.promotions.api;

import java.math.BigDecimal;
import java.time.Instant;

/** The commercial rules of one promotion, as plain values. The window is half-open: [startsAt, endsAt). */
public record PromotionTerms(Long id, Instant startsAt, Instant endsAt, BigDecimal basePct, BigDecimal randomPct,
		BigDecimal frequentBonusPct, int frequentMinOrders, int frequentWindowDays) {

	public boolean contains(Instant moment) {
		return !moment.isBefore(startsAt) && moment.isBefore(endsAt);
	}

}
