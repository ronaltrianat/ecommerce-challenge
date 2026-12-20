package com.thomasgreg.ecommerce.orders;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.thomasgreg.ecommerce.inventory.api.InsufficientStockException;
import com.thomasgreg.ecommerce.orders.application.OrderLine;
import com.thomasgreg.ecommerce.orders.application.OrderViews.PlacedOrder;
import com.thomasgreg.ecommerce.orders.application.OrderPlacementService;
import com.thomasgreg.ecommerce.orders.application.PlaceOrderCommand;
import com.thomasgreg.ecommerce.support.ApiIT;


/**
 * Real threads against a real PostgreSQL. These are the tests that would fail if stock were checked in
 * Java (read, compare, write) instead of in the single conditional UPDATE.
 */
class OrderConcurrencyIT extends ApiIT {

	@Autowired
	OrderPlacementService placement;

	/** Runs all tasks at the same instant (a start gate) and returns each outcome: the value or the exception. */
	private static <T> List<Object> runTogether(List<Callable<T>> tasks) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
		CountDownLatch ready = new CountDownLatch(tasks.size());
		CountDownLatch go = new CountDownLatch(1);
		List<Future<Object>> futures = new ArrayList<>();
		for (Callable<T> task : tasks) {
			futures.add(pool.submit(() -> {
				ready.countDown();
				go.await();
				try {
					return (Object) task.call();
				}
				catch (Exception e) {
					return e;
				}
			}));
		}
		ready.await();
		go.countDown();
		List<Object> outcomes = new ArrayList<>();
		for (Future<Object> f : futures) {
			outcomes.add(f.get(60, TimeUnit.SECONDS));
		}
		pool.shutdown();
		return outcomes;
	}

	@Test
	void fiftyBuyersCompeteForTenUnitsAndExactlyTenWin() throws Exception {
		long product = createProduct(adminToken(), "HOT", "10.00", 10);
		List<Long> customers = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			customers.add(newCustomer().id());
		}
		List<Callable<PlacedOrder>> tasks = new ArrayList<>();
		for (int i = 0; i < 50; i++) {
			long customer = customers.get(i % customers.size());
			tasks.add(() -> placement.place(PlaceOrderCommand.standard(customer, UUID.randomUUID(), List.of(new OrderLine(product, 1)))));
		}

		List<Object> outcomes = runTogether(tasks);

		long wins = outcomes.stream().filter(o -> o instanceof PlacedOrder).count();
		long soldOut = outcomes.stream().filter(o -> o instanceof InsufficientStockException).count();
		assertThat(outcomes).filteredOn(o -> o instanceof Exception && !(o instanceof InsufficientStockException))
			.as("no other failure (deadlock, constraint violation...) is acceptable").isEmpty();
		assertThat(wins).isEqualTo(10);
		assertThat(soldOut).isEqualTo(40);
		assertThat(stockOf(product)).isZero();
		assertThat(count("orders")).isEqualTo(10);
		assertThat(jdbc.sql("SELECT sum(quantity) FROM order_item").query(Long.class).single()).isEqualTo(10);
		assertThat(jdbc.sql("SELECT sum(delta) FROM inventory_movement WHERE reason = 'ORDER'").query(Long.class).single()).isEqualTo(-10);
	}

	@Test
	void ordersWithOverlappingProductsInDifferentOrderNeverDeadlock() throws Exception {
		String admin = adminToken();
		long first = createProduct(admin, "A", "1.00", 1000);
		long second = createProduct(admin, "B", "1.00", 1000);
		long customer = newCustomer().id();
		List<Callable<PlacedOrder>> tasks = new ArrayList<>();
		for (int i = 0; i < 30; i++) {
			// Half the buyers list A then B, the other half B then A: without ordered locking this deadlocks.
			List<OrderLine> lines = i % 2 == 0
					? List.of(new OrderLine(first, 1), new OrderLine(second, 1))
					: List.of(new OrderLine(second, 1), new OrderLine(first, 1));
			tasks.add(() -> placement.place(PlaceOrderCommand.standard(customer, UUID.randomUUID(), lines)));
		}

		List<Object> outcomes = runTogether(tasks);

		assertThat(outcomes).allMatch(o -> o instanceof PlacedOrder);
		assertThat(stockOf(first)).isEqualTo(970);
		assertThat(stockOf(second)).isEqualTo(970);
	}

	@Test
	void identicalRequestsRacingWithTheSameKeyCreateOneOrderAndAllGetIt() throws Exception {
		long product = createProduct(adminToken(), "A", "10.00", 10);
		long customer = newCustomer().id();
		UUID key = UUID.randomUUID();
		List<Callable<PlacedOrder>> tasks = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			tasks.add(() -> placement.place(PlaceOrderCommand.standard(customer, key, List.of(new OrderLine(product, 2)))));
		}

		List<Object> outcomes = runTogether(tasks);

		assertThat(outcomes).allMatch(o -> o instanceof PlacedOrder);
		List<PlacedOrder> placed = outcomes.stream().map(o -> (PlacedOrder) o).toList();
		assertThat(placed).extracting(p -> p.order().id()).containsOnly(placed.get(0).order().id());
		assertThat(placed).filteredOn(p -> !p.replayed()).hasSize(1);
		assertThat(count("orders")).isEqualTo(1);
		assertThat(stockOf(product)).isEqualTo(8);
	}

	@Test
	void simultaneousCancellationsReturnTheStockOnce() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 10);
		var customer = newCustomer();
		long orderId = id(postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), """
				{"items":[{"productId":%d,"quantity":3}]}""".formatted(product)));
		assertThat(stockOf(product)).isEqualTo(7);
		List<Callable<Integer>> tasks = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			tasks.add(() -> post("/api/v1/orders/" + orderId + "/cancel", customer.token(), null).andReturn().getResponse().getStatus());
		}

		List<Object> outcomes = runTogether(tasks);

		assertThat(outcomes).as("no 5xx, only 200 or 409").allMatch(o -> o.equals(200) || o.equals(409));
		assertThat(outcomes.stream().filter(o -> o.equals(200)).count()).isEqualTo(1);
		assertThat(stockOf(product)).as("stock returned exactly once").isEqualTo(10);
		assertThat(jdbc.sql("SELECT count(*) FROM inventory_movement WHERE reason = 'CANCEL'").query(Long.class).single()).isEqualTo(1);
	}

}
