package com.thomasgreg.ecommerce.users.application;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.thomasgreg.ecommerce.shared.AuditEvent;
import com.thomasgreg.ecommerce.shared.BusinessRuleException;
import com.thomasgreg.ecommerce.shared.CurrentUser;
import com.thomasgreg.ecommerce.shared.NotFoundException;
import com.thomasgreg.ecommerce.users.domain.Role;
import com.thomasgreg.ecommerce.users.domain.User;
import com.thomasgreg.ecommerce.users.domain.UserRepository;
import com.thomasgreg.ecommerce.users.domain.UserSpecifications;
import com.thomasgreg.ecommerce.users.domain.UserStatus;

/** User management for administrators. An admin cannot lock themselves out (demote or disable their own account). */
@Service
public class UserAdminService {

	private final UserRepository users;
	private final AuthService authService;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	UserAdminService(UserRepository users, AuthService authService, ApplicationEventPublisher events, Clock clock) {
		this.users = users;
		this.authService = authService;
		this.events = events;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public Page<User> search(String text, Role role, UserStatus status, Pageable pageable) {
		return users.findAll(UserSpecifications.matching(text, role, status), pageable);
	}

	@Transactional(readOnly = true)
	public User get(long id) {
		return users.findById(id).orElseThrow(UserAdminService::notFound);
	}

	@Transactional
	public User create(String email, String password, String fullName, Role role) {
		User user = authService.create(email, password, fullName, role);
		events.publishEvent(AuditEvent.of("USER_CREATED", "User", user.getId(), Map.of("email", user.getEmail(), "role", role.name())));
		return user;
	}

	@Transactional
	public User update(long id, String fullName, Role role) {
		User user = get(id);
		if (isSelf(id) && role != user.getRole()) {
			throw new BusinessRuleException("cannot_change_own_role", "You cannot change your own role.");
		}
		Map<String, Object> change = new LinkedHashMap<>();
		change.put("before", Map.of("fullName", user.getFullName(), "role", user.getRole().name()));
		user.update(fullName, role, clock.instant());
		change.put("after", Map.of("fullName", user.getFullName(), "role", user.getRole().name()));
		events.publishEvent(AuditEvent.of("USER_UPDATED", "User", id, change));
		return user;
	}

	@Transactional
	public User setStatus(long id, UserStatus status) {
		User user = get(id);
		if (isSelf(id) && status == UserStatus.DISABLED) {
			throw new BusinessRuleException("cannot_disable_self", "You cannot disable your own account.");
		}
		if (user.getStatus() != status) {
			Map<String, Object> change = Map.of("from", user.getStatus().name(), "to", status.name());
			user.setStatus(status, clock.instant());
			events.publishEvent(AuditEvent.of("USER_STATUS_CHANGED", "User", id, change));
		}
		return user;
	}

	private static boolean isSelf(long id) {
		return CurrentUser.get().map(a -> a.id() == id).orElse(false);
	}

	private static NotFoundException notFound() {
		return new NotFoundException("user_not_found", "User not found.");
	}

}
