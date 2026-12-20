package com.thomasgreg.ecommerce.users.web;

import java.util.Map;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.thomasgreg.ecommerce.shared.PageResponse;
import com.thomasgreg.ecommerce.shared.SortWhitelist;
import com.thomasgreg.ecommerce.users.application.UserAdminService;
import com.thomasgreg.ecommerce.users.domain.Role;
import com.thomasgreg.ecommerce.users.domain.UserStatus;
import com.thomasgreg.ecommerce.users.web.AuthDtos.UserResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users")
@PreAuthorize("hasRole('ADMIN')")
class UserAdminController {

	record CreateUserRequest(@NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(min = 8, max = 72) String password,
			@NotBlank @Size(max = 120) String fullName, @NotNull Role role) {
	}

	record UpdateUserRequest(@NotBlank @Size(max = 120) String fullName, @NotNull Role role) {
	}

	record StatusRequest(@NotNull UserStatus status) {
	}

	private static final SortWhitelist SORT = new SortWhitelist(
			Map.of("email", "email", "fullName", "fullName", "createdAt", "createdAt"), Sort.by("email"));

	private final UserAdminService service;

	UserAdminController(UserAdminService service) {
		this.service = service;
	}

	@GetMapping
	@Operation(summary = "Search users", description = "q matches email or name. sort: email, fullName, createdAt.")
	PageResponse<UserResponse> search(@RequestParam(required = false) String q, @RequestParam(required = false) Role role,
			@RequestParam(required = false) UserStatus status, @ParameterObject Pageable pageable) {
		return PageResponse.from(service.search(q, role, status, SORT.apply(pageable)), UserResponse::from);
	}

	@GetMapping("/{id}")
	UserResponse get(@PathVariable long id) {
		return UserResponse.from(service.get(id));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	UserResponse create(@Valid @RequestBody CreateUserRequest request) {
		return UserResponse.from(service.create(request.email(), request.password(), request.fullName(), request.role()));
	}

	@PutMapping("/{id}")
	UserResponse update(@PathVariable long id, @Valid @RequestBody UpdateUserRequest request) {
		return UserResponse.from(service.update(id, request.fullName(), request.role()));
	}

	@PatchMapping("/{id}/status")
	@Operation(summary = "Enable or disable an account",
			description = "A disabled user cannot log in. Tokens already issued stay valid until they expire (short TTL).")
	UserResponse setStatus(@PathVariable long id, @Valid @RequestBody StatusRequest request) {
		return UserResponse.from(service.setStatus(id, request.status()));
	}

}
