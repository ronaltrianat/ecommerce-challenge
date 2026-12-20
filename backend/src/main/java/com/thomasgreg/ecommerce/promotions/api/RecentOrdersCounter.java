package com.thomasgreg.ecommerce.promotions.api;

import java.time.Instant;

/** Supplied by the caller (orders) so promotions can decide "frequent customer" without knowing the orders. */
@FunctionalInterface
public interface RecentOrdersCounter {

	/** Non-cancelled orders of the customer created in [from, to). */
	long count(Instant from, Instant to);

}
