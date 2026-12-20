package com.thomasgreg.ecommerce.users.application;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The application fails at startup if the secret is missing or shorter than 32 characters (HS256). */
@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(@NotBlank @Size(min = 32) String secret, @NotNull Duration ttl) {

	public static final String ISSUER = "ecommerce-api";

}
