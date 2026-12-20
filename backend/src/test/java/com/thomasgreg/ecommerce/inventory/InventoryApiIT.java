package com.thomasgreg.ecommerce.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.thomasgreg.ecommerce.support.ApiIT;

class InventoryApiIT extends ApiIT {

	private static String delta(int value) {
		return """
				{"delta":%d,"note":"count"}""".formatted(value);
	}

	@Test
	void newProductsStartWithTheirInitialStockInTheKardex() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 12);

		get("/api/v1/inventory/" + product, admin).andExpect(jsonPath("$.quantityOnHand").value(12)).andExpect(jsonPath("$.sku").value("A"));
		get("/api/v1/inventory/" + product + "/movements", admin)
			.andExpect(jsonPath("$.content[0].reason").value("INITIAL")).andExpect(jsonPath("$.content[0].resultingQty").value(12));
	}

	@Test
	void adjustmentsMoveStockAndNeverBelowZero() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 5);

		post("/api/v1/inventory/" + product + "/adjustments", admin, delta(10)).andExpect(jsonPath("$.quantityOnHand").value(15));
		post("/api/v1/inventory/" + product + "/adjustments", admin, delta(-3)).andExpect(jsonPath("$.quantityOnHand").value(12));
		post("/api/v1/inventory/" + product + "/adjustments", admin, delta(-13))
			.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("insufficient_stock"));
		post("/api/v1/inventory/" + product + "/adjustments", admin, delta(0))
			.andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("zero_adjustment"));

		assertThat(stockOf(product)).isEqualTo(12);
		// newest first, with the resulting quantity after each change
		get("/api/v1/inventory/" + product + "/movements", admin)
			.andExpect(jsonPath("$.content[*].delta", contains(-3, 10, 5)))
			.andExpect(jsonPath("$.content[*].resultingQty", contains(12, 15, 5)))
			.andExpect(jsonPath("$.content[0].reason").value("ADJUSTMENT"));
		assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'STOCK_ADJUSTED'").query(Long.class).single()).isEqualTo(2);
	}

	@Test
	void adjustingAnUnknownProductIsNotFound() throws Exception {
		post("/api/v1/inventory/9999/adjustments", adminToken(), delta(1))
			.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("product_not_found"));
	}

	@Test
	void lowStockFilterAndTextSearchWork() throws Exception {
		String admin = adminToken();
		createProduct(admin, "LOW-1", "1.00", 2);
		createProduct(admin, "OK-1", "1.00", 50);
		createProduct(admin, "LOW-2", "1.00", 5);

		get("/api/v1/inventory?lowStock=true", admin).andExpect(jsonPath("$.content[*].sku", contains("LOW-1", "LOW-2")));
		get("/api/v1/inventory?lowStock=true&threshold=2", admin).andExpect(jsonPath("$.content[*].sku", contains("LOW-1")));
		get("/api/v1/inventory?q=ok", admin).andExpect(jsonPath("$.content[*].sku", contains("OK-1")));
		get("/api/v1/inventory", admin).andExpect(jsonPath("$.totalElements").value(3));
	}

	@Test
	void inventoryIsAdminOnly() throws Exception {
		var customer = newCustomer();

		get("/api/v1/inventory", customer.token()).andExpect(status().isForbidden());
		post("/api/v1/inventory/1/adjustments", customer.token(), delta(1)).andExpect(status().isForbidden());
	}

	@Test
	void orderMovementsRecordWhoBoughtAndWhichOrder() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 10);
		var customer = newCustomer();
		long orderId = id(postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), """
				{"items":[{"productId":%d,"quantity":4}]}""".formatted(product)));

		get("/api/v1/inventory/" + product + "/movements", admin)
			.andExpect(jsonPath("$.content[0].reason").value("ORDER"))
			.andExpect(jsonPath("$.content[0].orderId").value(orderId))
			.andExpect(jsonPath("$.content[0].actorId").value(customer.id()))
			.andExpect(jsonPath("$.content[0].resultingQty").value(6));
	}

}
