package com.thomasgreg.ecommerce.orders.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.Predicate;

public final class OrderSpecifications {

	private OrderSpecifications() {
	}

	public static Specification<Order> matching(Long customerId, OrderStatus status, Instant from, Instant to) {
		return (root, query, cb) -> {
			List<Predicate> p = new ArrayList<>();
			if (customerId != null) {
				p.add(cb.equal(root.get("customerId"), customerId));
			}
			if (status != null) {
				p.add(cb.equal(root.get("status"), status));
			}
			if (from != null) {
				p.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
			}
			if (to != null) {
				p.add(cb.lessThan(root.get("createdAt"), to));
			}
			return cb.and(p.toArray(Predicate[]::new));
		};
	}

}
