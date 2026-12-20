package com.thomasgreg.ecommerce.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import com.thomasgreg.ecommerce.support.ApiIT;

class UserAdminApiIT extends ApiIT {

	private static String email() {
		return "managed-" + UUID.randomUUID() + "@example.com";
	}

	@Test
	void userManagementIsAdminOnly() throws Exception {
		var customer = newCustomer();

		get("/api/v1/users", customer.token()).andExpect(status().isForbidden());
		post("/api/v1/users", customer.token(), """
				{"email":"x@example.com","password":"Str0ng-Password","fullName":"X","role":"ADMIN"}""").andExpect(status().isForbidden());
	}

	@Test
	void anAdminCanCreateListFilterAndUpdateUsers() throws Exception {
		String admin = adminToken();
		String email = email();

		long id = id(post("/api/v1/users", admin, """
				{"email":"%s","password":"Str0ng-Password","fullName":"New Admin","role":"ADMIN"}""".formatted(email))
			.andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("ADMIN")));

		get("/api/v1/users?q=" + email.substring(0, 20) + "&role=ADMIN", admin).andExpect(jsonPath("$.content[*].email", hasItem(email)));
		get("/api/v1/users?role=CUSTOMER", admin).andExpect(jsonPath("$.content[*].email", org.hamcrest.Matchers.not(hasItem(email))));
		call(HttpMethod.PUT, "/api/v1/users/" + id, admin, """
				{"fullName":"Renamed","role":"CUSTOMER"}""").andExpect(jsonPath("$.fullName").value("Renamed")).andExpect(jsonPath("$.role").value("CUSTOMER"));
		get("/api/v1/users/999999", admin).andExpect(status().isNotFound());
		get("/api/v1/users?sort=passwordHash", admin).andExpect(status().isBadRequest());
	}

	@Test
	void aDisabledUserCannotLogInAndCanBeEnabledAgain() throws Exception {
		String admin = adminToken();
		var customer = newCustomer();

		call(HttpMethod.PATCH, "/api/v1/users/" + customer.id() + "/status", admin, """
				{"status":"DISABLED"}""").andExpect(jsonPath("$.status").value("DISABLED"));
		post("/api/v1/auth/login", null, """
				{"email":"%s","password":"%s"}""".formatted(customer.email(), PASSWORD)).andExpect(status().isUnauthorized());

		call(HttpMethod.PATCH, "/api/v1/users/" + customer.id() + "/status", admin, """
				{"status":"ACTIVE"}""").andExpect(status().isOk());
		post("/api/v1/auth/login", null, """
				{"email":"%s","password":"%s"}""".formatted(customer.email(), PASSWORD)).andExpect(status().isOk());
		assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'USER_STATUS_CHANGED'").query(Long.class).single()).isEqualTo(2);
	}

	@Test
	void anAdminCannotLockThemselvesOut() throws Exception {
		String admin = adminToken();
		long adminId = jdbc.sql("SELECT id FROM app_user WHERE email = :e").param("e", ADMIN_EMAIL).query(Long.class).single();

		call(HttpMethod.PATCH, "/api/v1/users/" + adminId + "/status", admin, """
				{"status":"DISABLED"}""").andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("cannot_disable_self"));
		call(HttpMethod.PUT, "/api/v1/users/" + adminId, admin, """
				{"fullName":"Administrator","role":"CUSTOMER"}""").andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("cannot_change_own_role"));
		call(HttpMethod.PUT, "/api/v1/users/" + adminId, admin, """
				{"fullName":"Admin Renamed","role":"ADMIN"}""").andExpect(status().isOk()); // renaming oneself is fine
	}

	@Test
	void changingYourPasswordRequiresTheCurrentOneAndInvalidatesTheOld() throws Exception {
		var customer = newCustomer();

		call(HttpMethod.PATCH, "/api/v1/auth/password", customer.token(), """
				{"currentPassword":"not-the-password","newPassword":"An0ther-Password"}""")
			.andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("wrong_password"));
		call(HttpMethod.PATCH, "/api/v1/auth/password", customer.token(), """
				{"currentPassword":"%s","newPassword":"short"}""".formatted(PASSWORD)).andExpect(status().isBadRequest());
		call(HttpMethod.PATCH, "/api/v1/auth/password", customer.token(), """
				{"currentPassword":"%s","newPassword":"An0ther-Password"}""".formatted(PASSWORD)).andExpect(status().isNoContent());

		post("/api/v1/auth/login", null, """
				{"email":"%s","password":"%s"}""".formatted(customer.email(), PASSWORD)).andExpect(status().isUnauthorized());
		post("/api/v1/auth/login", null, """
				{"email":"%s","password":"An0ther-Password"}""".formatted(customer.email())).andExpect(status().isOk());
		// The audit trail knows it happened but never contains a password.
		String all = jdbc.sql("SELECT string_agg(coalesce(details::text, ''), ' ') FROM audit_log").query(String.class).single();
		assertThat(all).doesNotContain("An0ther-Password").doesNotContain(PASSWORD);
		assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE action = 'PASSWORD_CHANGED'").query(Long.class).single()).isEqualTo(1);
	}

}
