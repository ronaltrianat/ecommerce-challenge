package com.thomasgreg.ecommerce.users.application;

import java.nio.charset.StandardCharsets;
import java.time.Clock;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import com.thomasgreg.ecommerce.shared.AuditEvent;
import com.thomasgreg.ecommerce.shared.BusinessRuleException;
import com.thomasgreg.ecommerce.shared.ConflictException;
import com.thomasgreg.ecommerce.shared.NotFoundException;
import com.thomasgreg.ecommerce.users.domain.Role;
import com.thomasgreg.ecommerce.users.domain.User;
import com.thomasgreg.ecommerce.users.domain.UserRepository;

@Service
public class AuthService {

	/** bcrypt only uses the first 72 bytes of a password; longer ones are rejected instead of silently truncated. */
	static final int MAX_PASSWORD_BYTES = 72;

	private final UserRepository users;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final Clock clock;
	private final ApplicationEventPublisher events;
	/** Compared against when the email is unknown, so "no such user" costs the same time as "wrong password". */
	private final String dummyHash;

	public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService, Clock clock,
			ApplicationEventPublisher events) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.clock = clock;
		this.events = events;
		this.dummyHash = passwordEncoder.encode("not-a-real-password");
	}

	/** Public registration always creates a CUSTOMER; ADMIN accounts are created by an admin or by bootstrap. */
	@Transactional
	public User register(String email, String password, String fullName) {
		User user = create(email, password, fullName, Role.CUSTOMER);
		events.publishEvent(AuditEvent.of("USER_REGISTERED", "User", user.getId(), Map.of("email", user.getEmail())));
		return user;
	}

	@Transactional
	public User create(String email, String password, String fullName, Role role) {
		if (tooLong(password)) {
			throw new BusinessRuleException("password_too_long", "The password must be at most 72 bytes long.");
		}
		String normalized = User.normalizeEmail(email);
		if (users.existsByEmail(normalized)) {
			throw emailTaken();
		}
		try {
			return users.saveAndFlush(User.create(normalized, passwordEncoder.encode(password), fullName, role, clock.instant()));
		}
		catch (DataIntegrityViolationException race) {
			// Two concurrent registrations passed the check above; the unique index decided.
			throw emailTaken();
		}
	}

	/**
	 * Deliberately not @Transactional: the audit entry opens its own transaction, and holding a connection while asking
	 * for a second one exhausts the pool when several users log in at once. It also keeps bcrypt outside any transaction.
	 */
	public JwtService.IssuedToken login(String email, String password) {
		User user = users.findByEmail(User.normalizeEmail(email)).orElse(null);
		String hash = user != null ? user.getPasswordHash() : dummyHash;
		boolean matches = !tooLong(password) && passwordEncoder.matches(password, hash);
		// One message for every failure: the response never reveals whether the email exists.
		if (user == null || !matches || !user.isActive()) {
			// Written in its own transaction: the login fails, the evidence stays.
			events.publishEvent(AuditEvent.independent("LOGIN_FAILED", "User", user == null ? null : user.getId(),
					Map.of("email", User.normalizeEmail(email), "reason", user == null ? "unknown_user" : !user.isActive() ? "disabled" : "bad_password"),
					user == null ? null : user.getId(), User.normalizeEmail(email)));
			throw new BadCredentialsException("Invalid credentials");
		}
		events.publishEvent(AuditEvent.independent("LOGIN_SUCCEEDED", "User", user.getId(), Map.of(), user.getId(), user.getEmail()));
		return jwtService.issue(user);
	}

	@Transactional(readOnly = true)
	public User currentUser(long userId) {
		return users.findById(userId).orElseThrow(() -> new NotFoundException("user_not_found", "User not found."));
	}

	@Transactional
	public void changePassword(long userId, String currentPassword, String newPassword) {
		User user = users.findById(userId).orElseThrow(() -> new NotFoundException("user_not_found", "User not found."));
		if (tooLong(newPassword)) {
			throw new BusinessRuleException("password_too_long", "The password must be at most 72 bytes long.");
		}
		if (tooLong(currentPassword) || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
			throw new BusinessRuleException("wrong_password", "The current password is not correct.");
		}
		user.changePassword(passwordEncoder.encode(newPassword), clock.instant());
		events.publishEvent(AuditEvent.of("PASSWORD_CHANGED", "User", userId, Map.of()));
	}

	private static boolean tooLong(String password) {
		return password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
	}

	private static ConflictException emailTaken() {
		return new ConflictException("email_taken", "An account with this email already exists.");
	}

}
