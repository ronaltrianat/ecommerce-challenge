package com.thomasgreg.ecommerce.users.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Credentials of the first ADMIN. The password always comes from the environment, never from a migration. */
@ConfigurationProperties("app.bootstrap")
public record BootstrapProperties(String adminEmail, String adminPassword, String adminName) {

	public boolean enabled() {
		return adminEmail != null && !adminEmail.isBlank() && adminPassword != null && !adminPassword.isBlank();
	}

}
