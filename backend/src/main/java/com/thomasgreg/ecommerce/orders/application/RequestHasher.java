package com.thomasgreg.ecommerce.orders.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

import com.thomasgreg.ecommerce.orders.domain.OrderType;

/**
 * Fingerprint of what the customer asked for. Reusing an Idempotency-Key with a different request is an
 * error, while repeating the same request returns the original order.
 */
final class RequestHasher {

	private RequestHasher() {
	}

	static String hash(PlaceOrderCommand command, List<OrderLine> mergedLines) {
		String canonical = command.type() == OrderType.RANDOM
				? "RANDOM|" + command.randomItemCount()
				: "STANDARD|" + mergedLines.stream().map(l -> l.productId() + ":" + l.quantity()).collect(Collectors.joining(","));
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

}
