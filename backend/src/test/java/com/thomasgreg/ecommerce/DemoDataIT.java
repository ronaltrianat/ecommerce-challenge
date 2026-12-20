package com.thomasgreg.ecommerce;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.thomasgreg.ecommerce.support.IntegrationTest;

/** The demo profile must produce exactly the situation the demo video relies on. */
@IntegrationTest
@ActiveProfiles("demo")
class DemoDataIT {

	private static final String PASSWORD = "Demo-Password-1";

	@Autowired
	MockMvc mvc;

	private String token(String email) throws Exception {
		String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"%s","password":"%s"}""".formatted(email, PASSWORD)))
			.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	private org.springframework.test.web.servlet.ResultActions get(String path, String token) throws Exception {
		return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path).header("Authorization", "Bearer " + token));
	}

	@Test
	void allDemoAccountsCanLogInWithTheSharedPassword() throws Exception {
		for (String email : new String[] { "admin@demo.local", "ana@demo.local", "luis@demo.local", "maria@demo.local", "pedro@demo.local" }) {
			token(email);
		}
	}

	@Test
	void catalogHasFifteenProductsOneInactiveAndTwoLowStockItems() throws Exception {
		String admin = token("admin@demo.local");

		get("/api/v1/products?size=100", admin).andExpect(jsonPath("$.totalElements").value(15));
		get("/api/v1/products?active=false", admin).andExpect(jsonPath("$.content[*].sku", contains("OLD-001")));
		get("/api/v1/inventory?lowStock=true&threshold=5", admin).andExpect(jsonPath("$.content[*].sku", contains("COF-001", "DSK-001")));
		get("/api/v1/reports/active-products", admin).andExpect(jsonPath("$", hasSize(14)));
	}

	@Test
	void topFiveReportsHaveNoTies() throws Exception {
		String admin = token("admin@demo.local");

		get("/api/v1/reports/top-products", admin)
			.andExpect(jsonPath("$[*].sku", contains("MOU-001", "HDP-001", "KEY-001", "NTB-001", "BTL-001")))
			.andExpect(jsonPath("$[*].unitsSold", contains(11, 7, 6, 5, 4)));
		get("/api/v1/reports/top-customers", admin)
			.andExpect(jsonPath("$[*].email", contains("ana@demo.local", "maria@demo.local", "pedro@demo.local", "luis@demo.local")))
			.andExpect(jsonPath("$[*].orders", contains(6, 3, 2, 1)));
	}

	@Test
	void aPromotionIsInForceAndAnaIsFrequentButLuisIsNot() throws Exception {
		String ana = token("ana@demo.local");
		String luis = token("luis@demo.local");
		String basket = """
				{"items":[{"productId":%d,"quantity":1}]}""";
		long product = ((Number) JsonPath.read(get("/api/v1/products?q=MOU-001", ana).andReturn().getResponse().getContentAsString(),
				"$.content[0].id")).longValue();

		get("/api/v1/promotions/active", luis).andExpect(status().isOk());
		// 24.50: Luis (new) gets 10 % = 2.45; Ana (frequent) gets 10 + 5 = 15 % = 3.68
		mvc.perform(post("/api/v1/orders/quote").header("Authorization", "Bearer " + luis).contentType(MediaType.APPLICATION_JSON)
				.content(basket.formatted(product))).andExpect(jsonPath("$.pricing.discountTotal").value(2.45)).andExpect(jsonPath("$.pricing.frequentCustomer").value(false));
		mvc.perform(post("/api/v1/orders/quote").header("Authorization", "Bearer " + ana).contentType(MediaType.APPLICATION_JSON)
				.content(basket.formatted(product))).andExpect(jsonPath("$.pricing.discountTotal").value(3.68)).andExpect(jsonPath("$.pricing.frequentCustomer").value(true));
		// and a real random order works with the seeded stock
		String random = mvc.perform(post("/api/v1/orders/random").header("Authorization", "Bearer " + ana).header("Idempotency-Key", UUID.randomUUID().toString())
				.contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isCreated())
			.andExpect(jsonPath("$.discounts[0].percent").value(50.00)).andReturn().getResponse().getContentAsString();
		// The tests share one database: cancel it so this test does not change the rankings other tests assert on.
		long orderId = ((Number) JsonPath.read(random, "$.id")).longValue();
		mvc.perform(post("/api/v1/orders/" + orderId + "/cancel").header("Authorization", "Bearer " + ana)).andExpect(status().isOk());
	}

}
