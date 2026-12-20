package com.thomasgreg.ecommerce.orders.application;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;

import com.thomasgreg.ecommerce.inventory.api.AvailableProduct;
import com.thomasgreg.ecommerce.inventory.api.StockLine;

/**
 * Chooses the contents of a "pedido aleatorio". The random source is injected, so tests use a seeded
 * generator and get the same basket every time.
 */
public class RandomBasketPlanner {

	/** No more than this many units of one product, so a random order stays a small, plausible basket. */
	static final int MAX_UNITS_PER_PRODUCT = 3;

	private final RandomGenerator random;

	public RandomBasketPlanner(RandomGenerator random) {
		this.random = random;
	}

	/** Up to {@code itemCount} different products, each in a quantity that is actually available. */
	public List<StockLine> plan(int itemCount, List<AvailableProduct> candidates) {
		List<AvailableProduct> shuffled = new ArrayList<>(candidates);
		Collections.shuffle(shuffled, random);
		List<StockLine> lines = new ArrayList<>();
		for (AvailableProduct candidate : shuffled.subList(0, Math.min(itemCount, shuffled.size()))) {
			int maxUnits = Math.min(candidate.available(), MAX_UNITS_PER_PRODUCT);
			lines.add(new StockLine(candidate.productId(), 1 + random.nextInt(maxUnits)));
		}
		return lines;
	}

}
