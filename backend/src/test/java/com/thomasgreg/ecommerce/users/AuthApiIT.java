package com.thomasgreg.ecommerce.users;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.thomasgreg.ecommerce.shared.RequestIdFilter;
import com.thomasgreg.ecommerce.support.IntegrationTest;

@IntegrationTest
class AuthApiIT {

	private static final String PASSWORD = "Str0ng-Password";

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	private ResultActions register(String email, String password) throws Exception {
		return mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
			.content("""
				{"email":"%s","password":"%s","fullName":"Test User"}""".formatted(email, password)));
	}

	private ResultActions login(String email, String password) throws Exception {
		return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("""
				{"email":"%s","password":"%s"}""".formatted(email, password)));
	}

	private String tokenFor(String email, String password) throws Exception {
		String body = login(email, password).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	private static String uniqueEmail() {
		return "user-" + UUID.randomUUID() + "@example.com";
	}

	@Test
	void registerThenLoginThenMe() throws Exception {
		String email = uniqueEmail();
		register(email.toUpperCase(), PASSWORD)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.email").value(email))          // normalised to lowercase
			.andExpect(jsonPath("$.role").value("CUSTOMER"))      // public registration never yields ADMIN
			.andExpect(jsonPath("$.status").value("ACTIVE"))
			.andExpect(jsonPath("$.password").doesNotExist())
			.andExpect(jsonPath("$.passwordHash").doesNotExist());

		login(email, PASSWORD)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.tokenType").value("Bearer"))
			.andExpect(jsonPath("$.expiresIn").value(3600));

		mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + tokenFor(email, PASSWORD)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.email").value(email));
	}

	@Test
	void storedPasswordIsHashed() throws Exception {
		String email = uniqueEmail();
		register(email, PASSWORD).andExpect(status().isCreated());

		String stored = jdbc.sql("SELECT password_hash FROM app_user WHERE email = :e").param("e", email)
			.query(String.class).single();

		org.assertj.core.api.Assertions.assertThat(stored).startsWith("{bcrypt}").doesNotContain(PASSWORD);
	}

	@Test
	void duplicateEmailIsRejectedEvenWithDifferentCase() throws Exception {
		String email = uniqueEmail();
		register(email, PASSWORD).andExpect(status().isCreated());

		register(email.toUpperCase(), PASSWORD)
			.andExpect(status().isConflict())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.code").value("email_taken"))
			.andExpect(jsonPath("$.requestId").isNotEmpty());
	}

	@Test
	void invalidRegistrationListsEveryFieldError() throws Exception {
		mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"not-an-email","password":"short","fullName":""}"""))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.code").value("validation_failed"))
			.andExpect(jsonPath("$.errors", hasSize(3)));
	}

	@Test
	void passwordLongerThan72BytesIsRejectedNotTruncated() throws Exception {
		// 40 two-byte characters = 80 bytes: passes the 72-character limit but not bcrypt's 72-byte limit.
		register(uniqueEmail(), "ñ".repeat(40))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.code").value("password_too_long"));
	}

	@Test
	void wrongPasswordAndUnknownEmailAreIndistinguishable() throws Exception {
		String email = uniqueEmail();
		register(email, PASSWORD).andExpect(status().isCreated());

		String wrongPassword = login(email, "Wrong-Password-1").andExpect(status().isUnauthorized())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andReturn().getResponse().getContentAsString();
		String unknownEmail = login(uniqueEmail(), PASSWORD).andExpect(status().isUnauthorized())
			.andReturn().getResponse().getContentAsString();

		org.assertj.core.api.Assertions.assertThat((String) JsonPath.read(wrongPassword, "$.detail"))
			.isEqualTo(JsonPath.read(unknownEmail, "$.detail"));
		org.assertj.core.api.Assertions.assertThat((String) JsonPath.read(wrongPassword, "$.code"))
			.isEqualTo(JsonPath.read(unknownEmail, "$.code"));
	}

	@Test
	void disabledUserCannotLogIn() throws Exception {
		String email = uniqueEmail();
		register(email, PASSWORD).andExpect(status().isCreated());
		jdbc.sql("UPDATE app_user SET status = 'DISABLED' WHERE email = :e").param("e", email).update();

		login(email, PASSWORD).andExpect(status().isUnauthorized());
	}

	/**
	 * Regression: a login used to hold one connection while its audit entry asked for a second one, so more
	 * simultaneous logins than the pool has connections (10) blocked the whole API until the 30 s timeout.
	 */
	@Test
	void moreSimultaneousLoginsThanPooledConnectionsAllSucceed() throws Exception {
		String email = uniqueEmail();
		register(email, PASSWORD).andExpect(status().isCreated());
		int logins = 30;
		List<Callable<Integer>> tasks = new ArrayList<>();
		for (int i = 0; i < logins; i++) {
			String password = i % 2 == 0 ? PASSWORD : "Wrong-Password-1";
			tasks.add(() -> login(email, password).andReturn().getResponse().getStatus());
		}

		List<Integer> statuses = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(logins)) {
			for (Future<Integer> f : pool.invokeAll(tasks)) {
				statuses.add(f.get());
			}
		}

		org.assertj.core.api.Assertions.assertThat(statuses).containsOnly(200, 401);
		org.assertj.core.api.Assertions.assertThat(statuses).filteredOn(s -> s == 200).hasSize(logins / 2);
		org.assertj.core.api.Assertions.assertThat(jdbc.sql("SELECT count(*) FROM audit_log WHERE actor_name = :e AND action LIKE 'LOGIN_%'")
			.param("e", email).query(Integer.class).single()).as("every attempt is audited").isEqualTo(logins);
	}

	@Test
	void protectedEndpointRequiresAValidToken() throws Exception {
		mvc.perform(get("/api/v1/auth/me"))
			.andExpect(status().isUnauthorized())
			.andExpect(header().string("WWW-Authenticate", containsString("Bearer")))
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.code").value("unauthorized"));

		mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer not.a.token"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("unauthorized"));
	}

	@Test
	void customerCannotReachAdminAreaButAdminCan() throws Exception {
		String email = uniqueEmail();
		register(email, PASSWORD).andExpect(status().isCreated());

		mvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + tokenFor(email, PASSWORD)))
			.andExpect(status().isForbidden())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.code").value("forbidden"));

		// The bootstrapped admin carries ROLE_ADMIN in the token and is let through.
		mvc.perform(get("/api/v1/users").header("Authorization", "Bearer " + tokenFor("admin@test.local", "Admin-Password-123")))
			.andExpect(status().isOk());
	}

	@Test
	void requestIdIsEchoedWhenWellFormedAndReplacedWhenNot() throws Exception {
		mvc.perform(get("/actuator/health").header(RequestIdFilter.HEADER, "abc-123"))
			.andExpect(header().string(RequestIdFilter.HEADER, "abc-123"));

		mvc.perform(get("/actuator/health").header(RequestIdFilter.HEADER, "bad id\twith spaces"))
			.andExpect(header().string(RequestIdFilter.HEADER, not(containsString("bad"))));
	}

	@Test
	void healthAndOpenApiArePublic() throws Exception {
		mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
		mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
		mvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paths['/api/v1/auth/login']").exists());
	}

	@Test
	void unknownPathsAreNotExposedToAnonymousUsers() throws Exception {
		mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
	}

}
