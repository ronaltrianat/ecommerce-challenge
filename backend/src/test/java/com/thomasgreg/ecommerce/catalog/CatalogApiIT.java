package com.thomasgreg.ecommerce.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.thomasgreg.ecommerce.support.ApiIT;

class CatalogApiIT extends ApiIT {

	private long product(String admin, String sku, String name, String price, Long categoryId) throws Exception {
		return id(post("/api/v1/products", admin, """
				{"sku":"%s","name":"%s","price":%s,"categoryId":%s,"initialStock":5}""".formatted(sku, name, price, categoryId)));
	}

	@Test
	void onlyAdminsCanWriteTheCatalog() throws Exception {
		var customer = newCustomer();

		post("/api/v1/products", customer.token(), """
				{"sku":"X","name":"X","price":1}""").andExpect(status().isForbidden());
		post("/api/v1/categories", customer.token(), """
				{"name":"Kitchen"}""").andExpect(status().isForbidden());
		post("/api/v1/products", null, """
				{"sku":"X","name":"X","price":1}""").andExpect(status().isUnauthorized());
	}

	@Test
	void creatingNormalisesTheSkuAndRejectsDuplicatesIgnoringCase() throws Exception {
		String admin = adminToken();

		post("/api/v1/products", admin, """
				{"sku":"mug-01","name":"Mug","price":5.00}""")
			.andExpect(status().isCreated()).andExpect(jsonPath("$.sku").value("MUG-01")).andExpect(jsonPath("$.active").value(true));
		post("/api/v1/products", admin, """
				{"sku":"MUG-01","name":"Other","price":1.00}""")
			.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("sku_taken"));
	}

	@Test
	void invalidProductsAreRejectedWithEveryFieldError() throws Exception {
		String admin = adminToken();

		post("/api/v1/products", admin, """
				{"sku":"bad sku!","name":"","price":-1}""")
			.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors", hasSize(3)));
		post("/api/v1/products", admin, """
				{"sku":"A","name":"A","price":1.999}""").andExpect(status().isBadRequest()); // three decimals
		post("/api/v1/products", admin, """
				{"sku":"A","name":"A","price":1,"categoryId":999}""")
			.andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("category_not_found"));
	}

	@Test
	void searchCombinesFiltersAndTreatsTextLiterally() throws Exception {
		String admin = adminToken();
		long kitchen = id(post("/api/v1/categories", admin, """
				{"name":"Kitchen"}"""));
		long office = id(post("/api/v1/categories", admin, """
				{"name":"Office"}"""));
		product(admin, "MUG-B", "Blue Mug", "5.00", kitchen);
		product(admin, "MUG-R", "Red Mug", "7.00", kitchen);
		long lamp = product(admin, "LAMP", "Desk Lamp", "30.00", office);
		product(admin, "SHIRT", "50% Cotton Shirt", "20.00", null);
		call(HttpMethod.DELETE, "/api/v1/products/" + lamp, admin, null).andExpect(status().isNoContent());

		get("/api/v1/products?q=mug", admin).andExpect(jsonPath("$.content[*].sku", containsInAnyOrder("MUG-B", "MUG-R")));
		get("/api/v1/products?q=BLUE", admin).andExpect(jsonPath("$.totalElements").value(1));                  // case-insensitive
		get("/api/v1/products?q=mug-r", admin).andExpect(jsonPath("$.content[0].name").value("Red Mug"));        // matches SKU too
		get("/api/v1/products?minPrice=6&maxPrice=25", admin).andExpect(jsonPath("$.content[*].sku", containsInAnyOrder("MUG-R", "SHIRT")));
		get("/api/v1/products?categoryId=" + kitchen, admin).andExpect(jsonPath("$.totalElements").value(2));
		get("/api/v1/products?categoryId=" + kitchen + "&maxPrice=5.50", admin).andExpect(jsonPath("$.content[0].sku").value("MUG-B"));
		get("/api/v1/products?active=false", admin).andExpect(jsonPath("$.content[*].sku", contains("LAMP")));
		// '%' and '_' are matched literally, not as LIKE wildcards
		mvc.perform(MockMvcRequestBuilders.get("/api/v1/products").param("q", "%").header("Authorization", "Bearer " + admin))
			.andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].sku").value("SHIRT"));
		mvc.perform(MockMvcRequestBuilders.get("/api/v1/products").param("q", "_").header("Authorization", "Bearer " + admin))
			.andExpect(jsonPath("$.totalElements").value(0));
		get("/api/v1/products?createdFrom=2999-01-01T00:00:00Z", admin).andExpect(jsonPath("$.totalElements").value(0));
		get("/api/v1/products?createdTo=2999-01-01T00:00:00Z", admin).andExpect(jsonPath("$.totalElements").value(4));
		get("/api/v1/products/999999", admin).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("product_not_found"));
	}

	@Test
	void customersOnlySeeActiveProducts() throws Exception {
		String admin = adminToken();
		product(admin, "A", "Visible", "1.00", null);
		long hidden = product(admin, "B", "Hidden", "1.00", null);
		call(HttpMethod.PATCH, "/api/v1/products/" + hidden + "/active", admin, """
				{"active":false}""").andExpect(status().isOk());
		var customer = newCustomer();

		get("/api/v1/products", customer.token()).andExpect(jsonPath("$.content[*].sku", contains("A")));
		get("/api/v1/products?active=false", customer.token()).andExpect(jsonPath("$.totalElements").value(1)); // the filter cannot reveal inactive ones
		get("/api/v1/products/" + hidden, customer.token()).andExpect(status().isNotFound());
		get("/api/v1/products/" + hidden, admin).andExpect(status().isOk());
	}

	@Test
	void pagingAndSortingAreBoundedAndWhitelisted() throws Exception {
		String admin = adminToken();
		product(admin, "A", "Alpha", "30.00", null);
		product(admin, "B", "Bravo", "10.00", null);
		product(admin, "C", "Charlie", "20.00", null);

		get("/api/v1/products?size=2&page=0&sort=price,desc", admin)
			.andExpect(jsonPath("$.content[*].sku", contains("A", "C")))
			.andExpect(jsonPath("$.totalPages").value(2)).andExpect(jsonPath("$.totalElements").value(3));
		get("/api/v1/products?size=2&page=1&sort=price,desc", admin).andExpect(jsonPath("$.content[*].sku", contains("B")));
		get("/api/v1/products?sort=passwordHash,asc", admin)
			.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("invalid_sort"));
		get("/api/v1/products?size=100000", admin).andExpect(jsonPath("$.size").value(100));                     // capped
	}

	@Test
	void editingWithAStaleVersionIsRefusedInsteadOfOverwriting() throws Exception {
		String admin = adminToken();
		long id = product(admin, "A", "Alpha", "10.00", null);
		long version = ((Number) json(get("/api/v1/products/" + id, admin), "$.version")).longValue();

		call(HttpMethod.PUT, "/api/v1/products/" + id, admin, """
				{"name":"By first admin","price":11,"version":%d}""".formatted(version))
			.andExpect(status().isOk()).andExpect(jsonPath("$.version").value(version + 1));
		call(HttpMethod.PUT, "/api/v1/products/" + id, admin, """
				{"name":"By second admin, stale","price":12,"version":%d}""".formatted(version))
			.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("concurrent_modification"));

		get("/api/v1/products/" + id, admin).andExpect(jsonPath("$.name").value("By first admin")).andExpect(jsonPath("$.price").value(11.00));
	}

	@Test
	void categoriesAreUniqueAndSorted() throws Exception {
		String admin = adminToken();
		post("/api/v1/categories", admin, """
				{"name":"Zeta"}""").andExpect(status().isCreated());
		post("/api/v1/categories", admin, """
				{"name":"Alpha"}""").andExpect(status().isCreated());
		post("/api/v1/categories", admin, """
				{"name":"Alpha"}""").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("category_exists"));

		get("/api/v1/categories", newCustomer().token()).andExpect(jsonPath("$[*].name", contains("Alpha", "Zeta")));
	}

	@Test
	void changesAreAuditedWithBeforeAndAfter() throws Exception {
		String admin = adminToken();
		long id = product(admin, "A", "Alpha", "10.00", null);
		long version = ((Number) json(get("/api/v1/products/" + id, admin), "$.version")).longValue();
		call(HttpMethod.PUT, "/api/v1/products/" + id, admin, """
				{"name":"Alpha 2","price":15,"version":%d}""".formatted(version)).andExpect(status().isOk());

		String details = jdbc.sql("SELECT details::text FROM audit_log WHERE action = 'PRODUCT_UPDATED' AND entity_id = :id")
			.param("id", String.valueOf(id)).query(String.class).single();

		assertThat(details).contains("\"before\"").contains("\"after\"").contains("Alpha 2").contains("15");
		assertThat(jdbc.sql("SELECT actor_name FROM audit_log WHERE action = 'PRODUCT_UPDATED'").query(String.class).single())
			.isEqualTo(ADMIN_EMAIL);
	}

}
