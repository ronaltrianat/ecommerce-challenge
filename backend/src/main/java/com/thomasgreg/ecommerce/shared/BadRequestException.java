package com.thomasgreg.ecommerce.shared;

import org.springframework.http.HttpStatus;

/** 400: the request itself is malformed (e.g. an unknown sort field). */
public class BadRequestException extends ApiException {

	public BadRequestException(String code, String message) {
		super(HttpStatus.BAD_REQUEST, code, message);
	}

}
