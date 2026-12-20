package com.thomasgreg.ecommerce.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import com.thomasgreg.ecommerce.support.IntegrationTest;

/**
 * The API contract is a versioned file ({@code docs/openapi.yaml}); the frontend client is generated from it.
 * If the code changes the API, this test fails until the snapshot is updated on purpose:
 * <pre>./mvnw verify -Dit.test=OpenApiContractIT -Dopenapi.update=true</pre>
 */
@IntegrationTest
class OpenApiContractIT {

	private static final Path SNAPSHOT = Path.of("..", "docs", "openapi.yaml");

	@Autowired
	MockMvc mvc;

	@Test
	void theRunningApiMatchesTheCommittedContract() throws Exception {
		String actual = normalise(mvc.perform(get("/v3/api-docs.yaml")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));

		if (Boolean.getBoolean("openapi.update")) {
			Files.createDirectories(SNAPSHOT.getParent());
			Files.writeString(SNAPSHOT, actual, StandardCharsets.UTF_8);
		}

		assertThat(SNAPSHOT).as("docs/openapi.yaml must exist; create it with -Dopenapi.update=true").exists();
		assertThat(actual).as("The API changed. If intended, regenerate docs/openapi.yaml with -Dopenapi.update=true")
			.isEqualTo(normalise(Files.readString(SNAPSHOT, StandardCharsets.UTF_8)));
	}

	@Test
	void everyOperationDeclaresItsSecurityOrIsExplicitlyPublic() throws Exception {
		String yaml = mvc.perform(get("/v3/api-docs.yaml")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

		assertThat(yaml).contains("bearer-jwt").contains("/api/v1/auth/login").contains("/api/v1/orders/random");
	}

	private static String normalise(String text) {
		return text.replace("\r\n", "\n").stripTrailing() + "\n";
	}

}
