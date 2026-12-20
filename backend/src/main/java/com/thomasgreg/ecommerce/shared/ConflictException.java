package com.thomasgreg.ecommerce.shared;

import org.springframework.http.HttpStatus;

/** 409: the request is valid but conflicts with the current state (duplicate, insufficient stock...). */
public class ConflictException extends ApiException {

	public ConflictException(String code, String message) {
		super(HttpStatus.CONFLICT, code, message);
	}

}
