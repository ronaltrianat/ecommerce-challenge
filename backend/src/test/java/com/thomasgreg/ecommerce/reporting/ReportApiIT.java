package com.thomasgreg.ecommerce.reporting;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import com.thomasgreg.ecommerce.support.ApiIT;

class ReportApiIT extends ApiIT {

	private long order(Customer customer, long product, int quantity) throws Exception {
		return id(postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), """
				{"items":[{"productId":%d,"quantity":%d}]}""".formatted(product, quantity)).andExpect(status().isCreated()));
	}

	@Test
	void reportsAreAdminOnly() throws Exception {
		var customer = newCustomer();

		get("/api/v1/reports/active-products", customer.token()).andExpect(status().isForbidden());
		get("/api/v1/reports/top-products", customer.token()).andExpect(status().isForbidden());
		get("/api/v1/reports/top-customers", customer.token()).andExpect(status().isForbidden());
	}

	@Test
	void activeProductsListsOnlyActiveOnesWithTheirStock() throws Exception {
		String admin = adminToken();
		createProduct(admin, "B", "2.00", 7);
		long gone = createProduct(admin, "A", "1.00", 3);
		createProduct(admin, "C", "3.00", 0);
		call(HttpMethod.DELETE, "/api/v1/products/" + gone, admin, null);

		get("/api/v1/reports/active-products", admin)
			.andExpect(jsonPath("$", hasSize(2)))
			.andExpect(jsonPath("$[*].sku", contains("B", "C")))   // ordered by name
			.andExpect(jsonPath("$[0].stock").value(7));
	}

	@Test
	void topProductsRankByUnitsWithDeterministicTieBreaksAndIgnoreCancelledOrders() throws Exception {
		String admin = adminToken();
		long p1 = createProduct(admin, "P1", "10.00", 500);
		long p2 = createProduct(admin, "P2", "10.00", 500);
		long p3 = createProduct(admin, "P3", "20.00", 500);
		long p4 = createProduct(admin, "P4", "5.00", 500);
		long p5 = createProduct(admin, "P5", "5.00", 500);
		long p6 = createProduct(admin, "P6", "5.00", 500);
		var c1 = newCustomer();
		var c2 = newCustomer();
		var c3 = newCustomer();
		// Units: P1=10, P2=7, P3=7 (more revenue than P2), P4=4, P5=2, P6=2 (same revenue as P5, higher id)
		order(c1, p1, 10);
		order(c1, p2, 3);
		order(c1, p3, 3);
		order(c2, p2, 4);
		order(c2, p3, 4);
		order(c1, p4, 4);
		order(c2, p5, 2);
		order(c3, p6, 1);
		order(c3, p6, 1);
		long cancelled = order(c3, p6, 50); // would make P6 the best seller if it counted
		post("/api/v1/orders/" + cancelled + "/cancel", c3.token(), null).andExpect(status().isOk());

		get("/api/v1/reports/top-products", admin)
			.andExpect(jsonPath("$", hasSize(5)))
			.andExpect(jsonPath("$[*].sku", contains("P1", "P3", "P2", "P4", "P5")))
			.andExpect(jsonPath("$[0].unitsSold").value(10))
			.andExpect(jsonPath("$[1].grossRevenue").value(140.00))
			.andExpect(jsonPath("$[2].grossRevenue").value(70.00));
		get("/api/v1/reports/top-products?limit=2", admin).andExpect(jsonPath("$[*].sku", contains("P1", "P3")));
		get("/api/v1/reports/top-products?limit=0", admin).andExpect(status().isBadRequest());
		get("/api/v1/reports/top-products?from=2999-01-01T00:00:00Z", admin).andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void topCustomersRankByOrdersThenSpendAndIgnoreCancelledOrders() throws Exception {
		String admin = adminToken();
		long expensive = createProduct(admin, "X", "100.00", 500);
		long cheap = createProduct(admin, "Y", "1.00", 500);
		var c1 = newCustomer();
		var c2 = newCustomer();
		var c3 = newCustomer();
		var c4 = newCustomer();
		order(c1, cheap, 1);
		order(c1, cheap, 1);
		order(c1, cheap, 1);   // 3 orders
		order(c2, expensive, 1);
		order(c2, cheap, 1);   // 2 orders, 101.00
		order(c3, cheap, 1);
		order(c3, cheap, 1);   // 2 orders, 2.00 -> ranks below c2
		long cancelled = order(c4, cheap, 1);
		order(c4, cheap, 1);
		post("/api/v1/orders/" + cancelled + "/cancel", c4.token(), null).andExpect(status().isOk()); // c4 has 1 valid order

		get("/api/v1/reports/top-customers", admin)
			.andExpect(jsonPath("$[*].customerId", contains((int) c1.id(), (int) c2.id(), (int) c3.id(), (int) c4.id())))
			.andExpect(jsonPath("$[0].orders").value(3))
			.andExpect(jsonPath("$[1].totalSpent").value(101.00))
			.andExpect(jsonPath("$[3].orders").value(1));
		get("/api/v1/reports/top-customers?limit=1", admin).andExpect(jsonPath("$", hasSize(1)));
	}

	@Test
	void emptyDataGivesEmptyReportsNotErrors() throws Exception {
		String admin = adminToken();

		get("/api/v1/reports/active-products", admin).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
		get("/api/v1/reports/top-products", admin).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
		get("/api/v1/reports/top-customers", admin).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
	}

}
