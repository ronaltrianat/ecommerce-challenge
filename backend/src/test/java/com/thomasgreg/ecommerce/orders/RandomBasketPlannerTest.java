package com.thomasgreg.ecommerce.orders;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.thomasgreg.ecommerce.inventory.api.AvailableProduct;
import com.thomasgreg.ecommerce.inventory.api.StockLine;
import com.thomasgreg.ecommerce.orders.application.RandomBasketPlanner;

class RandomBasketPlannerTest {

	private static final List<AvailableProduct> CATALOG = IntStream.rangeClosed(1, 20)
		.mapToObj(i -> new AvailableProduct(i, i == 3 ? 1 : 100)).toList();

	@Test
	void picksTheRequestedNumberOfDifferentProducts() {
		List<StockLine> basket = new RandomBasketPlanner(new Random(1)).plan(4, CATALOG);

		assertThat(basket).hasSize(4);
		assertThat(basket.stream().map(StockLine::productId).collect(Collectors.toSet())).hasSize(4);
	}

	@Test
	void neverAsksForMoreThanIsAvailableOrMoreThanTheCap() {
		for (long seed = 0; seed < 200; seed++) {
			for (StockLine line : new RandomBasketPlanner(new Random(seed)).plan(5, CATALOG)) {
				int available = line.productId() == 3 ? 1 : 100;
				assertThat(line.quantity()).isBetween(1, Math.min(available, RandomBasketPlannerLimits.MAX));
			}
		}
	}

	@Test
	void theSameSeedGivesTheSameBasket() {
		assertThat(new RandomBasketPlanner(new Random(42)).plan(3, CATALOG)).isEqualTo(new RandomBasketPlanner(new Random(42)).plan(3, CATALOG));
	}

	@Test
	void differentSeedsExploreDifferentProducts() {
		Set<Long> seen = IntStream.range(0, 100).boxed()
			.flatMap(seed -> new RandomBasketPlanner(new Random(seed)).plan(1, CATALOG).stream())
			.map(StockLine::productId).collect(Collectors.toSet());

		assertThat(seen.size()).as("a random order should reach most of the catalog").isGreaterThan(10);
	}

	@Test
	void ifFewerProductsExistThanRequestedItTakesThemAll() {
		List<AvailableProduct> two = List.of(new AvailableProduct(1, 10), new AvailableProduct(2, 10));

		assertThat(new RandomBasketPlanner(new Random(1)).plan(5, two)).hasSize(2);
	}

	@Test
	void anEmptyCatalogGivesAnEmptyBasket() {
		assertThat(new RandomBasketPlanner(new Random(1)).plan(3, List.of())).isEmpty();
	}

	@Test
	void doesNotModifyTheCandidateList() {
		List<AvailableProduct> before = List.copyOf(CATALOG);

		new RandomBasketPlanner(new Random(7)).plan(5, CATALOG);

		assertThat(CATALOG).isEqualTo(before);
	}

	/** The cap is an implementation constant; mirrored here so the test documents the contract. */
	private static final class RandomBasketPlannerLimits {
		static final int MAX = 3;
	}

}
