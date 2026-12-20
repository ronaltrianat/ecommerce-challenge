package com.thomasgreg.ecommerce.shared;

import org.springframework.http.HttpStatus;

/** Base type for expected business/API errors; the global handler maps it to a ProblemDetail. */
public abstract class ApiException extends RuntimeException {

	private final HttpStatus status;
	private final String code;

	protected ApiException(HttpStatus status, String code, String message) {
		super(message);
		this.status = status;
		this.code = code;
	}

	public HttpStatus status() {
		return status;
	}

	/** Stable, machine-readable identifier (e.g. "email_taken") that clients can switch on. */
	public String code() {
		return code;
	}

}
