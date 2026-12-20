package com.thomasgreg.ecommerce.promotions;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import com.thomasgreg.ecommerce.support.ApiIT;

class PromotionApiIT extends ApiIT {

	private static final Instant JAN = Instant.parse("2030-01-01T00:00:00Z");
	private static final Instant FEB = Instant.parse("2030-02-01T00:00:00Z");
	private static final Instant MAR = Instant.parse("2030-03-01T00:00:00Z");

	private static String body(Instant from, Instant to, int base, int random, int bonus, boolean active, Long version) {
		return """
				{"name":"Promo","startsAt":"%s","endsAt":"%s","basePct":%d,"randomPct":%d,"frequentBonusPct":%d,
				 "frequentMinOrders":3,"frequentWindowDays":90,"active":%s%s}"""
			.formatted(from, to, base, random, bonus, active, version == null ? "" : ",\"version\":" + version);
	}

	@Test
	void overlappingActiveWindowsAreRefusedButAdjacentOnesAreFine() throws Exception {
		String admin = adminToken();
		post("/api/v1/promotions", admin, body(JAN, FEB, 10, 50, 5, true, null)).andExpect(status().isCreated());

		post("/api/v1/promotions", admin, body(Instant.parse("2030-01-15T00:00:00Z"), MAR, 10, 50, 5, true, null))
			.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("promotion_overlap"));
		post("/api/v1/promotions", admin, body(FEB, MAR, 10, 50, 5, true, null)).andExpect(status().isCreated());   // starts when the other ends
		post("/api/v1/promotions", admin, body(JAN, MAR, 10, 50, 5, false, null)).andExpect(status().isCreated());  // inactive: may overlap
	}

	@Test
	void businessRulesOnTheConfigurationAreEnforced() throws Exception {
		String admin = adminToken();

		post("/api/v1/promotions", admin, body(FEB, JAN, 10, 50, 5, true, null))
			.andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("invalid_window"));
		post("/api/v1/promotions", admin, body(JAN, FEB, 10, 98, 5, true, null))
			.andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("discount_over_100"));
		post("/api/v1/promotions", admin, body(JAN, FEB, 101, 50, 5, true, null)).andExpect(status().isBadRequest());
		post("/api/v1/promotions", admin, body(JAN, FEB, -1, 50, 5, true, null)).andExpect(status().isBadRequest());
	}

	@Test
	void theActivePromotionIsVisibleToEveryoneButManagedByAdminsOnly() throws Exception {
		String admin = adminToken();
		var customer = newCustomer();
		get("/api/v1/promotions/active", customer.token()).andExpect(status().isNoContent());

		createCurrentPromotion(admin);

		get("/api/v1/promotions/active", customer.token()).andExpect(status().isOk())
			.andExpect(jsonPath("$.basePct").value(10)).andExpect(jsonPath("$.randomPct").value(50)).andExpect(jsonPath("$.frequentBonusPct").value(5));
		get("/api/v1/promotions", customer.token()).andExpect(status().isForbidden());
		post("/api/v1/promotions", customer.token(), body(JAN, FEB, 10, 50, 5, true, null)).andExpect(status().isForbidden());
		get("/api/v1/promotions", admin).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].inForceNow").value(true));
	}

	@Test
	void theWindowCanBeMovedLiveAndAStaleEditIsRefused() throws Exception {
		String admin = adminToken();
		createCurrentPromotion(admin);
		long id = ((Number) json(get("/api/v1/promotions", admin), "$[0].id")).longValue();
		long version = ((Number) json(get("/api/v1/promotions/" + id, admin), "$.version")).longValue();

		// Move the window into the future: it stops being in force right now.
		call(HttpMethod.PUT, "/api/v1/promotions/" + id, admin, body(JAN, FEB, 10, 50, 5, true, version))
			.andExpect(status().isOk()).andExpect(jsonPath("$.inForceNow").value(false)).andExpect(jsonPath("$.version").value(version + 1));
		get("/api/v1/promotions/active", admin).andExpect(status().isNoContent());

		call(HttpMethod.PUT, "/api/v1/promotions/" + id, admin, body(JAN, FEB, 20, 50, 5, true, version))
			.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("concurrent_modification"));
		call(HttpMethod.PUT, "/api/v1/promotions/" + id, admin, body(JAN, FEB, 20, 50, 5, true, null)).andExpect(status().isBadRequest());
	}

	@Test
	void promotionChangesAreAudited() throws Exception {
		String admin = adminToken();
		createCurrentPromotion(admin);

		get("/api/v1/audit-logs?action=PROMOTION_CREATED", admin).andExpect(jsonPath("$.totalElements").value(1));
	}

}
