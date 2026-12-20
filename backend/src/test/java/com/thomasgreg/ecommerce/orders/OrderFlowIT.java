package com.thomasgreg.ecommerce.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import com.thomasgreg.ecommerce.support.ApiIT;

/** The business flow end to end through the HTTP API, against a real PostgreSQL. */
class OrderFlowIT extends ApiIT {

	private static String order(long productId, int quantity) {
		return """
				{"items":[{"productId":%d,"quantity":%d}]}""".formatted(productId, quantity);
	}

	@Test
	void standardOrderInsideThePromotionGetsTenPercentAndTakesStock() throws Exception {
		String admin = adminToken();
		long a = createProduct(admin, "A", "20.00", 10);
		long b = createProduct(admin, "B", "15.50", 10);
		createCurrentPromotion(admin);
		var customer = newCustomer();

		postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), """
				{"items":[{"productId":%d,"quantity":2},{"productId":%d,"quantity":1}]}""".formatted(a, b))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.type").value("STANDARD"))
			.andExpect(jsonPath("$.subtotal").value(55.50))     // 2 x 20.00 + 15.50
			.andExpect(jsonPath("$.discountTotal").value(5.55))  // 10 %
			.andExpect(jsonPath("$.total").value(49.95))
			.andExpect(jsonPath("$.discounts", hasSize(1)))
			.andExpect(jsonPath("$.discounts[0].ruleCode").value("RANGE_BASE"))
			.andExpect(jsonPath("$.items", hasSize(2)));

		assertThat(stockOf(a)).isEqualTo(8);
		assertThat(stockOf(b)).isEqualTo(9);
		// Kardex: INITIAL (10) then ORDER (-2) for product A
		assertThat(jdbc.sql("SELECT string_agg(reason || ':' || delta, ',' ORDER BY id) FROM inventory_movement WHERE product_id = :p")
			.param("p", a).query(String.class).single()).isEqualTo("INITIAL:10,ORDER:-2");
		assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'ORDER_PLACED'").query(Long.class).single()).isEqualTo(1);
	}

	@Test
	void ordersOutsideAnyPromotionPayFullPrice() throws Exception {
		String admin = adminToken();
		long a = createProduct(admin, "A", "20.00", 10);
		Instant now = Instant.now();
		createPromotion(admin, now.minusSeconds(7 * 86_400), now.minusSeconds(86_400)); // ended yesterday
		var customer = newCustomer();

		postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), order(a, 1))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.discountTotal").value(0.00))
			.andExpect(jsonPath("$.total").value(20.00))
			.andExpect(jsonPath("$.promotionId").doesNotExist())
			.andExpect(jsonPath("$.discounts", hasSize(0)));
	}

	@Test
	void randomOrderGetsFiftyPercentAndTheServerChoosesTheProducts() throws Exception {
		String admin = adminToken();
		for (String sku : List.of("A", "B", "C", "D")) {
			createProduct(admin, sku, "30.00", 5);
		}
		createCurrentPromotion(admin);
		var customer = newCustomer();

		var result = postWithKey("/api/v1/orders/random", customer.token(), UUID.randomUUID(), """
				{"itemCount":2}""")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.type").value("RANDOM"))
			.andExpect(jsonPath("$.items", hasSize(2)))
			.andExpect(jsonPath("$.discounts", hasSize(1)))                       // 50 % replaces 10 %, they do not stack
			.andExpect(jsonPath("$.discounts[0].ruleCode").value("RANDOM_ORDER"))
			.andExpect(jsonPath("$.discounts[0].percent").value(50.00));

		BigDecimal subtotal = new BigDecimal(json(result, "$.subtotal").toString());
		BigDecimal total = new BigDecimal(json(result, "$.total").toString());
		assertThat(total).isEqualByComparingTo(subtotal.subtract(subtotal.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP)));
		// Stock really left: 4 products x 5 units = 20, minus what the order contains
		int units = ((List<?>) json(result, "$.items[*].quantity")).stream().mapToInt(o -> ((Number) o).intValue()).sum();
		assertThat(jdbc.sql("SELECT sum(quantity_on_hand) FROM inventory").query(Long.class).single()).isEqualTo(20L - units);
	}

	@Test
	void frequentCustomerGetsAnExtraFivePointsOnTopOfEitherDiscount() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "100.00", 50);
		createProduct(admin, "B", "100.00", 50);
		createCurrentPromotion(admin);
		var frequent = newCustomer();
		for (int daysAgo : List.of(5, 20, 60)) { // three orders in the last 90 days
			insertHistoricOrder(frequent.id(), daysAgo);
		}

		postWithKey("/api/v1/orders", frequent.token(), UUID.randomUUID(), order(product, 1))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.frequentCustomer").value(true))
			.andExpect(jsonPath("$.discountTotal").value(15.00))   // 10 + 5
			.andExpect(jsonPath("$.total").value(85.00))
			.andExpect(jsonPath("$.discounts", hasSize(2)));

		postWithKey("/api/v1/orders/random", frequent.token(), UUID.randomUUID(), """
				{"itemCount":1}""")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.discounts[0].ruleCode").value("RANDOM_ORDER"))
			.andExpect(jsonPath("$.discounts[1].ruleCode").value("FREQUENT_CUSTOMER"))
			.andExpect(jsonPath("$.discounts[0].percent").value(50.00))
			.andExpect(jsonPath("$.discounts[1].percent").value(5.00));   // 50 + 5 = 55 %
	}

	@Test
	void aCustomerWithOnlyTwoRecentOrdersIsNotFrequent() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "100.00", 50);
		createCurrentPromotion(admin);
		var customer = newCustomer();
		insertHistoricOrder(customer.id(), 5);
		insertHistoricOrder(customer.id(), 20);
		insertHistoricOrder(customer.id(), 200); // too old to count

		postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), order(product, 1))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.frequentCustomer").value(false))
			.andExpect(jsonPath("$.discountTotal").value(10.00));
	}

	@Test
	void insufficientStockRejectsTheWholeOrderAndLeavesNothingBehind() throws Exception {
		String admin = adminToken();
		long plenty = createProduct(admin, "A", "10.00", 5);   // lower id: reserved first, must be rolled back
		long scarce = createProduct(admin, "B", "10.00", 1);
		var customer = newCustomer();

		postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), """
				{"items":[{"productId":%d,"quantity":2},{"productId":%d,"quantity":2}]}""".formatted(plenty, scarce))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("insufficient_stock"));

		assertThat(stockOf(plenty)).isEqualTo(5);
		assertThat(stockOf(scarce)).isEqualTo(1);
		assertThat(count("orders")).isZero();
		assertThat(count("order_item")).isZero();
		assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'ORDER_PLACED'").query(Long.class).single()).isZero();
	}

	@Test
	void retryingWithTheSameKeyReturnsTheOriginalOrderWithoutTakingStockTwice() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 10);
		var customer = newCustomer();
		UUID key = UUID.randomUUID();

		long first = id(postWithKey("/api/v1/orders", customer.token(), key, order(product, 3)).andExpect(status().isCreated()));
		long second = id(postWithKey("/api/v1/orders", customer.token(), key, order(product, 3)).andExpect(status().isOk()));

		assertThat(second).isEqualTo(first);
		assertThat(count("orders")).isEqualTo(1);
		assertThat(stockOf(product)).isEqualTo(7);
	}

	@Test
	void reusingAKeyForADifferentRequestIsRejected() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 10);
		var customer = newCustomer();
		UUID key = UUID.randomUUID();
		postWithKey("/api/v1/orders", customer.token(), key, order(product, 1)).andExpect(status().isCreated());

		postWithKey("/api/v1/orders", customer.token(), key, order(product, 2))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.code").value("idempotency_key_reused"));
		assertThat(stockOf(product)).isEqualTo(9);
	}

	@Test
	void sameKeyFromAnotherCustomerIsIndependent() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 10);
		var ana = newCustomer();
		var luis = newCustomer();
		UUID key = UUID.randomUUID();

		postWithKey("/api/v1/orders", ana.token(), key, order(product, 1)).andExpect(status().isCreated());
		postWithKey("/api/v1/orders", luis.token(), key, order(product, 1)).andExpect(status().isCreated());

		assertThat(count("orders")).isEqualTo(2);
	}

	@Test
	void theIdempotencyKeyHeaderIsRequired() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 10);
		var customer = newCustomer();

		post("/api/v1/orders", customer.token(), order(product, 1)).andExpect(status().isBadRequest());
	}

	@Test
	void inactiveOrUnknownProductsCannotBeOrdered() throws Exception {
		String admin = adminToken();
		long inactive = createProduct(admin, "A", "10.00", 10);
		call(HttpMethod.DELETE, "/api/v1/products/" + inactive, admin, null).andExpect(status().isNoContent());
		var customer = newCustomer();

		postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), order(inactive, 1))
			.andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("product_unavailable"));
		postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), order(999_999, 1))
			.andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("product_unavailable"));
	}

	@Test
	void invalidOrdersAreRejectedBeforeAnyWork() throws Exception {
		var customer = newCustomer();

		postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), """
				{"items":[]}""").andExpect(status().isBadRequest());
		postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), """
				{"items":[{"productId":1,"quantity":0}]}""").andExpect(status().isBadRequest());
	}

	@Test
	void aRandomOrderWithNothingInStockIsRefused() throws Exception {
		String admin = adminToken();
		createProduct(admin, "A", "10.00", 0);
		var customer = newCustomer();

		postWithKey("/api/v1/orders/random", customer.token(), UUID.randomUUID(), "{}")
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.code").value("no_products_available"));
	}

	@Test
	void cancellingReturnsTheStockOnceAndOnlyOnce() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 10);
		var customer = newCustomer();
		long orderId = id(postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), order(product, 4)));
		assertThat(stockOf(product)).isEqualTo(6);

		post("/api/v1/orders/" + orderId + "/cancel", customer.token(), null)
			.andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
		assertThat(stockOf(product)).isEqualTo(10);

		post("/api/v1/orders/" + orderId + "/cancel", customer.token(), null)
			.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("order_not_cancellable"));
		assertThat(stockOf(product)).isEqualTo(10);
	}

	@Test
	void customersCannotSeeOrCancelOthersOrders() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 10);
		var ana = newCustomer();
		var luis = newCustomer();
		long orderId = id(postWithKey("/api/v1/orders", ana.token(), UUID.randomUUID(), order(product, 1)));

		get("/api/v1/orders/" + orderId, luis.token()).andExpect(status().isNotFound());
		post("/api/v1/orders/" + orderId + "/cancel", luis.token(), null).andExpect(status().isNotFound());
		get("/api/v1/orders/" + orderId, ana.token()).andExpect(status().isOk());
		get("/api/v1/orders/" + orderId, admin).andExpect(status().isOk());

		// the list is scoped too, even if luis asks for ana's customerId
		get("/api/v1/orders?customerId=" + ana.id(), luis.token()).andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(0));
		get("/api/v1/orders", ana.token()).andExpect(jsonPath("$.totalElements").value(1));
		get("/api/v1/orders?customerId=" + ana.id(), admin).andExpect(jsonPath("$.totalElements").value(1));
	}

	@Test
	void aQuoteShowsTheDiscountWithoutSavingAnythingOrTakingStock() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "20.00", 10);
		createCurrentPromotion(admin);
		var customer = newCustomer();

		post("/api/v1/orders/quote", customer.token(), order(product, 2))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.pricing.subtotal").value(40.00))
			.andExpect(jsonPath("$.pricing.discountTotal").value(4.00))
			.andExpect(jsonPath("$.pricing.total").value(36.00));

		assertThat(count("orders")).isZero();
		assertThat(stockOf(product)).isEqualTo(10);
	}

	@Test
	void theSameProductListedTwiceIsMergedIntoOneLine() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 10);
		var customer = newCustomer();

		postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), """
				{"items":[{"productId":%d,"quantity":1},{"productId":%d,"quantity":2}]}""".formatted(product, product))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.items", hasSize(1)))
			.andExpect(jsonPath("$.items[0].quantity").value(3))
			.andExpect(jsonPath("$.subtotal").value(closeTo(30.00, 0.001)));
	}

	@Test
	void theOrderKeepsThePriceItWasBoughtAtEvenIfTheCatalogChangesLater() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 10);
		var customer = newCustomer();
		long orderId = id(postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), order(product, 1)));
		long version = ((Number) json(get("/api/v1/products/" + product, admin), "$.version")).longValue();

		call(HttpMethod.PUT, "/api/v1/products/" + product, admin, """
				{"name":"Renamed","price":99.99,"version":%d}""".formatted(version)).andExpect(status().isOk());

		get("/api/v1/orders/" + orderId, customer.token())
			.andExpect(jsonPath("$.items[0].unitPrice").value(10.00))
			.andExpect(jsonPath("$.items[0].name").value("Product A"))
			.andExpect(jsonPath("$.total").value(10.00));
	}

}
