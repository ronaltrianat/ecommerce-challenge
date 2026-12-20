package com.thomasgreg.ecommerce.promotions.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.thomasgreg.ecommerce.promotions.api.OrderKind;
import com.thomasgreg.ecommerce.promotions.api.PricingResult;
import com.thomasgreg.ecommerce.promotions.api.PricingService;
import com.thomasgreg.ecommerce.promotions.api.PromotionTerms;
import com.thomasgreg.ecommerce.promotions.api.RecentOrdersCounter;
import com.thomasgreg.ecommerce.promotions.domain.Promotion;
import com.thomasgreg.ecommerce.promotions.domain.PromotionRepository;
import com.thomasgreg.ecommerce.promotions.domain.pricing.DiscountContext;
import com.thomasgreg.ecommerce.promotions.domain.pricing.DiscountEngine;

@Service
class PricingServiceImpl implements PricingService {

	private final PromotionRepository promotions;
	private final DiscountEngine engine;

	PricingServiceImpl(PromotionRepository promotions, DiscountEngine engine) {
		this.promotions = promotions;
		this.engine = engine;
	}

	@Override
	@Transactional(readOnly = true)
	public PricingResult price(BigDecimal subtotal, OrderKind kind, Instant now, RecentOrdersCounter recentOrders) {
		Optional<PromotionTerms> terms = activeAt(now);
		boolean frequent = terms.map(t -> isFrequent(t, now, recentOrders)).orElse(false);
		return engine.calculate(new DiscountContext(subtotal, kind, now, terms.orElse(null), frequent));
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<PromotionTerms> activeAt(Instant now) {
		return promotions.findActiveAt(now).map(Promotion::terms);
	}

	/** Frequent = at least N non-cancelled orders in the last D days (the order being priced does not count). */
	private static boolean isFrequent(PromotionTerms terms, Instant now, RecentOrdersCounter recentOrders) {
		Instant from = now.minus(terms.frequentWindowDays(), ChronoUnit.DAYS);
		return recentOrders.count(from, now) >= terms.frequentMinOrders();
	}

}
