package com.thomasgreg.ecommerce.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

import com.thomasgreg.ecommerce.support.ApiIT;

class AuditApiIT extends ApiIT {

	@Test
	void onlyAdminsCanReadTheTrail() throws Exception {
		get("/api/v1/audit-logs", newCustomer().token()).andExpect(status().isForbidden());
		get("/api/v1/audit-logs", null).andExpect(status().isUnauthorized());
	}

	@Test
	void entriesRecordWhoWhatAndTheRequestThatCausedIt() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 3);

		get("/api/v1/audit-logs?entityType=Product&entityId=" + product, admin)
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].action").value("PRODUCT_CREATED"))
			.andExpect(jsonPath("$.content[0].actorName").value(ADMIN_EMAIL))
			.andExpect(jsonPath("$.content[0].requestId").isNotEmpty())
			.andExpect(jsonPath("$.content[0].details.sku").value("A"))
			.andExpect(jsonPath("$.content[0].details.price").value(10.00));
	}

	@Test
	void filtersByActionActorAndPeriodAndPagesNewestFirst() throws Exception {
		String admin = adminToken();
		createProduct(admin, "A", "1.00", 1);
		createProduct(admin, "B", "1.00", 1);
		createProduct(admin, "C", "1.00", 1);

		get("/api/v1/audit-logs?action=PRODUCT_CREATED&size=2", admin)
			.andExpect(jsonPath("$.totalElements").value(3)).andExpect(jsonPath("$.totalPages").value(2))
			.andExpect(jsonPath("$.content[0].details.sku").value("C"));
		get("/api/v1/audit-logs?action=NOTHING", admin).andExpect(jsonPath("$.totalElements").value(0));
		get("/api/v1/audit-logs?from=2999-01-01T00:00:00Z", admin).andExpect(jsonPath("$.totalElements").value(0));
		get("/api/v1/audit-logs?size=1000", admin).andExpect(status().isBadRequest());
	}

	@Test
	void anOperationThatFailsLeavesNoAuditEntryBehind() throws Exception {
		String admin = adminToken();
		long product = createProduct(admin, "A", "10.00", 1);
		var customer = newCustomer();

		postWithKey("/api/v1/orders", customer.token(), UUID.randomUUID(), """
				{"items":[{"productId":%d,"quantity":5}]}""".formatted(product)).andExpect(status().isConflict());

		// The entry is written in the same transaction as the change: rolled back together.
		assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'ORDER_PLACED'").query(Long.class).single()).isZero();
	}

	@Test
	void failedLoginsAreRecordedEvenThoughTheirTransactionRollsBack() throws Exception {
		var customer = newCustomer();

		post("/api/v1/auth/login", null, """
				{"email":"%s","password":"wrong-password"}""".formatted(customer.email())).andExpect(status().isUnauthorized());
		post("/api/v1/auth/login", null, """
				{"email":"nobody@example.com","password":"whatever-123"}""").andExpect(status().isUnauthorized());

		get("/api/v1/audit-logs?action=LOGIN_FAILED", adminToken())
			.andExpect(jsonPath("$.totalElements").value(2))
			.andExpect(jsonPath("$.content[*].actorName", hasItem(customer.email())))
			.andExpect(jsonPath("$.content[*].actorName", hasItem("nobody@example.com")))
			.andExpect(jsonPath("$.content[*].details.reason", hasItem("bad_password")))
			.andExpect(jsonPath("$.content[*].details.reason", hasItem("unknown_user")));
	}

	@Test
	void theTrailCannotBeAlteredEvenWithDirectDatabaseAccess() throws Exception {
		createProduct(adminToken(), "A", "1.00", 1);

		assertThatThrownBy(() -> jdbc.sql("UPDATE audit_log SET actor_name = 'someone else'").update())
			.isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
		assertThatThrownBy(() -> jdbc.sql("DELETE FROM audit_log").update())
			.isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
		assertThat(jdbc.sql("SELECT count(*) FROM audit_log").query(Long.class).single()).isPositive();
	}

	@Test
	void everyEntryHasAnActionAndAnEntityType() throws Exception {
		String admin = adminToken();
		createProduct(admin, "A", "1.00", 1);
		newCustomer();

		get("/api/v1/audit-logs?size=100", admin)
			.andExpect(jsonPath("$.content[*].action", everyItem(org.hamcrest.Matchers.notNullValue())))
			.andExpect(jsonPath("$.content[*].entityType", everyItem(org.hamcrest.Matchers.notNullValue())))
			.andExpect(jsonPath("$.content[0].id", org.hamcrest.Matchers.notNullValue()));
	}

}
