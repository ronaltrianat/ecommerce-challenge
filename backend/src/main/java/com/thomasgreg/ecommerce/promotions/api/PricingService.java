package com.thomasgreg.ecommerce.promotions.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

/** Public contract of the promotions module. */
public interface PricingService {

	/** Prices an order created at {@code now}. Outside any promotion window the discount is zero. */
	PricingResult price(BigDecimal subtotal, OrderKind kind, Instant now, RecentOrdersCounter recentOrders);

	/** The promotion in force at {@code now}, if any. */
	Optional<PromotionTerms> activeAt(Instant now);

}
