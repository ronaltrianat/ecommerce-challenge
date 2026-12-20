package com.thomasgreg.ecommerce.users.web;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.thomasgreg.ecommerce.users.application.AuthService;
import com.thomasgreg.ecommerce.users.application.JwtService;
import com.thomasgreg.ecommerce.users.web.AuthDtos.ChangePasswordRequest;
import com.thomasgreg.ecommerce.users.web.AuthDtos.LoginRequest;
import com.thomasgreg.ecommerce.users.web.AuthDtos.RegisterRequest;
import com.thomasgreg.ecommerce.users.web.AuthDtos.TokenResponse;
import com.thomasgreg.ecommerce.users.web.AuthDtos.UserResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth")
class AuthController {

	private final AuthService authService;

	AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	@SecurityRequirements
	@Operation(summary = "Create a CUSTOMER account")
	UserResponse register(@Valid @RequestBody RegisterRequest request) {
		return UserResponse.from(authService.register(request.email(), request.password(), request.fullName()));
	}

	@PostMapping("/login")
	@SecurityRequirements
	@Operation(summary = "Exchange credentials for a Bearer token")
	TokenResponse login(@Valid @RequestBody LoginRequest request) {
		JwtService.IssuedToken token = authService.login(request.email(), request.password());
		return new TokenResponse(token.value(), "Bearer", token.expiresInSeconds());
	}

	@GetMapping("/me")
	@Operation(summary = "The authenticated user")
	UserResponse me(@AuthenticationPrincipal Jwt jwt) {
		return UserResponse.from(authService.currentUser(Long.parseLong(jwt.getSubject())));
	}

	@PatchMapping("/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Change my own password")
	void changePassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangePasswordRequest request) {
		authService.changePassword(Long.parseLong(jwt.getSubject()), request.currentPassword(), request.newPassword());
	}

}
