package com.thomasgreg.ecommerce.shared;

import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** Who is calling: read from the validated JWT of the current request. */
public final class CurrentUser {

	/** The authenticated caller. */
	public record Actor(long id, String email, boolean admin) {
	}

	private CurrentUser() {
	}

	public static Optional<Actor> get() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
			return Optional.empty();
		}
		boolean admin = auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
		return Optional.of(new Actor(Long.parseLong(jwt.getSubject()), jwt.getClaimAsString("email"), admin));
	}

	public static Actor require() {
		return get().orElseThrow(() -> new IllegalStateException("No authenticated user in the current context"));
	}

}
