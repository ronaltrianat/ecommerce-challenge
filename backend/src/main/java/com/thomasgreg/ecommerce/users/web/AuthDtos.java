package com.thomasgreg.ecommerce.users.web;

import com.thomasgreg.ecommerce.users.domain.Role;
import com.thomasgreg.ecommerce.users.domain.User;
import com.thomasgreg.ecommerce.users.domain.UserStatus;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request and response bodies of the auth endpoints. */
final class AuthDtos {

	private AuthDtos() {
	}

	record RegisterRequest(
			@NotBlank @Email @Size(max = 254) String email,
			@NotBlank @Size(min = 8, max = 72) String password,
			@NotBlank @Size(max = 120) String fullName) {
	}

	record LoginRequest(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 128) String password) {
	}

	record ChangePasswordRequest(@NotBlank @Size(max = 128) String currentPassword,
			@NotBlank @Size(min = 8, max = 72) String newPassword) {
	}

	record TokenResponse(String accessToken, String tokenType, long expiresIn) {
	}

	record UserResponse(Long id, String email, String fullName, Role role, UserStatus status) {

		static UserResponse from(User user) {
			return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole(), user.getStatus());
		}
	}

}
