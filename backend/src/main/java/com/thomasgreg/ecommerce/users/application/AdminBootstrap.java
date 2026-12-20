package com.thomasgreg.ecommerce.users.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.thomasgreg.ecommerce.users.domain.Role;
import com.thomasgreg.ecommerce.users.domain.UserRepository;

/** Creates the first ADMIN when the database has no users and bootstrap credentials are configured. */
@Component
class AdminBootstrap implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

	private final UserRepository users;
	private final AuthService authService;
	private final BootstrapProperties properties;

	AdminBootstrap(UserRepository users, AuthService authService, BootstrapProperties properties) {
		this.users = users;
		this.authService = authService;
		this.properties = properties;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (!properties.enabled() || users.count() > 0) {
			return;
		}
		String name = properties.adminName() == null || properties.adminName().isBlank() ? "Administrator" : properties.adminName();
		authService.create(properties.adminEmail(), properties.adminPassword(), name, Role.ADMIN);
		log.info("Created the initial admin account {}", properties.adminEmail());
	}

}
