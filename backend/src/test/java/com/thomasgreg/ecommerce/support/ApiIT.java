package com.thomasgreg.ecommerce.support;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.jayway.jsonpath.JsonPath;

/** Helpers shared by the API integration tests. Every test starts from an empty business-data state. */
@IntegrationTest
public abstract class ApiIT {

	public static final String ADMIN_EMAIL = "admin@test.local";
	public static final String ADMIN_PASSWORD = "Admin-Password-123";
	public static final String PASSWORD = "Str0ng-Password";

	/** A registered customer and a ready-to-use Bearer token. */
	public record Customer(long id, String email, String token) {
	}

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected JdbcClient jdbc;

	/** Business tables are emptied before every test; users stay (the bootstrapped admin must survive). */
	@BeforeEach
	void cleanBusinessData() {
		jdbc.sql("""
				TRUNCATE order_discount, order_item, inventory_movement, orders, inventory, product, category,
				         promotion, audit_log RESTART IDENTITY CASCADE""").update();
	}

	protected ResultActions call(HttpMethod method, String path, String token, String jsonBody) throws Exception {
		MockHttpServletRequestBuilder request = MockMvcRequestBuilders.request(method, path).accept(MediaType.APPLICATION_JSON);
		if (token != null) {
			request.header("Authorization", "Bearer " + token);
		}
		if (jsonBody != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(jsonBody);
		}
		return mvc.perform(request);
	}

	protected ResultActions get(String path, String token) throws Exception {
		return call(HttpMethod.GET, path, token, null);
	}

	protected ResultActions post(String path, String token, String body) throws Exception {
		return call(HttpMethod.POST, path, token, body);
	}

	protected ResultActions postWithKey(String path, String token, UUID key, String body) throws Exception {
		MockHttpServletRequestBuilder request = MockMvcRequestBuilders.post(path).accept(MediaType.APPLICATION_JSON)
			.header("Authorization", "Bearer " + token).header("Idempotency-Key", key.toString())
			.contentType(MediaType.APPLICATION_JSON).content(body == null ? "{}" : body);
		return mvc.perform(request);
	}

	protected String login(String email, String password) throws Exception {
		String body = post("/api/v1/auth/login", null, """
				{"email":"%s","password":"%s"}""".formatted(email, password)).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	protected String adminToken() throws Exception {
		return login(ADMIN_EMAIL, ADMIN_PASSWORD);
	}

	protected Customer newCustomer() throws Exception {
		String email = "cust-" + UUID.randomUUID() + "@example.com";
		String body = post("/api/v1/auth/register", null, """
				{"email":"%s","password":"%s","fullName":"Customer %s"}""".formatted(email, PASSWORD, email.substring(5, 13)))
			.andReturn().getResponse().getContentAsString();
		long id = ((Number) JsonPath.read(body, "$.id")).longValue();
		return new Customer(id, email, login(email, PASSWORD));
	}

	protected static long id(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	protected static <T> T json(ResultActions result, String path) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
	}

	protected long createProduct(String adminToken, String sku, String price, int stock) throws Exception {
		return id(post("/api/v1/products", adminToken, """
				{"sku":"%s","name":"Product %s","price":%s,"initialStock":%d}""".formatted(sku, sku, price, stock)));
	}

	protected void createPromotion(String adminToken, Instant starts, Instant ends) throws Exception {
		post("/api/v1/promotions", adminToken, """
				{"name":"Test promo","startsAt":"%s","endsAt":"%s","basePct":10,"randomPct":50,"frequentBonusPct":5,
				 "frequentMinOrders":3,"frequentWindowDays":90,"active":true}""".formatted(starts, ends));
	}

	/** A promotion that is in force right now. */
	protected void createCurrentPromotion(String adminToken) throws Exception {
		Instant now = Instant.now();
		createPromotion(adminToken, now.minusSeconds(86_400), now.plusSeconds(86_400));
	}

	protected int stockOf(long productId) {
		return jdbc.sql("SELECT quantity_on_hand FROM inventory WHERE product_id = :id").param("id", productId)
			.query(Integer.class).single();
	}

	protected long count(String table) {
		return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
	}

	/** Inserts a PLACED order created {@code daysAgo} days ago, to make a customer "frequent". */
	protected void insertHistoricOrder(long customerId, int daysAgo) {
		jdbc.sql("""
				INSERT INTO orders (customer_id, status, order_type, created_at, subtotal, discount_total, total, idempotency_key, request_hash)
				VALUES (:c, 'PLACED', 'STANDARD', now() - make_interval(days => :d), 10, 0, 10, :k, repeat('a', 64))""")
			.param("c", customerId).param("d", daysAgo).param("k", UUID.randomUUID()).update();
	}

}
