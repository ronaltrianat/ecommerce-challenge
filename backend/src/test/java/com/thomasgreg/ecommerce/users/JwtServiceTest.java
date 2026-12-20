package com.thomasgreg.ecommerce.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.util.ReflectionTestUtils;

import com.thomasgreg.ecommerce.users.application.JwtConfig;
import com.thomasgreg.ecommerce.users.application.JwtProperties;
import com.thomasgreg.ecommerce.users.application.JwtService;
import com.thomasgreg.ecommerce.users.domain.Role;
import com.thomasgreg.ecommerce.users.domain.User;

class JwtServiceTest {

	private static final JwtProperties PROPS = new JwtProperties("unit-test-secret-with-at-least-32-chars", Duration.ofHours(1));

	private static User user(long id, Role role) {
		User user = User.create("Ana@Example.com", "{noop}x", "Ana", role, Instant.parse("2026-01-01T00:00:00Z"));
		ReflectionTestUtils.setField(user, "id", id);
		return user;
	}

	private static JwtService serviceAt(Instant now, JwtProperties props) {
		return new JwtService(JwtConfig.encoder(props), props, Clock.fixed(now, ZoneOffset.UTC));
	}

	@Test
	void issuedTokenCarriesSubjectEmailRolesAndExpiry() {
		Instant now = Instant.now();
		JwtService.IssuedToken token = serviceAt(now, PROPS).issue(user(42, Role.ADMIN));

		Jwt jwt = JwtConfig.decoder(PROPS).decode(token.value());

		assertThat(jwt.getSubject()).isEqualTo("42");
		assertThat(jwt.getClaimAsString("email")).isEqualTo("ana@example.com");
		assertThat(jwt.getClaimAsStringList("roles")).isEqualTo(List.of("ADMIN"));
		assertThat(jwt.getClaimAsString("iss")).isEqualTo(JwtProperties.ISSUER);
		assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofHours(1));
		assertThat(token.expiresInSeconds()).isEqualTo(3600);
	}

	@Test
	void expiredTokenIsRejected() {
		Instant twoHoursAgo = Instant.now().minus(Duration.ofHours(2));
		String token = serviceAt(twoHoursAgo, PROPS).issue(user(1, Role.CUSTOMER)).value();

		assertThatThrownBy(() -> JwtConfig.decoder(PROPS).decode(token)).isInstanceOf(JwtException.class);
	}

	@Test
	void tokenSignedWithAnotherSecretIsRejected() {
		JwtProperties other = new JwtProperties("another-secret-with-at-least-32-chars!!", Duration.ofHours(1));
		String token = serviceAt(Instant.now(), other).issue(user(1, Role.CUSTOMER)).value();

		assertThatThrownBy(() -> JwtConfig.decoder(PROPS).decode(token)).isInstanceOf(JwtException.class);
	}

	@Test
	void tamperedPayloadIsRejected() {
		String token = serviceAt(Instant.now(), PROPS).issue(user(1, Role.CUSTOMER)).value();
		String[] parts = token.split("\\.");
		// Swap the payload for another one, keeping the original signature.
		String forged = serviceAt(Instant.now(), PROPS).issue(user(1, Role.ADMIN)).value().split("\\.")[1];
		String tampered = parts[0] + "." + forged + "." + parts[2];

		assertThatThrownBy(() -> JwtConfig.decoder(PROPS).decode(tampered)).isInstanceOf(JwtException.class);
	}

}
