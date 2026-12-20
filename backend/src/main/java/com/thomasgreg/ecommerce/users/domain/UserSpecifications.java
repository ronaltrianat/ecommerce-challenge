package com.thomasgreg.ecommerce.users.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.Predicate;

public final class UserSpecifications {

	private UserSpecifications() {
	}

	public static Specification<User> matching(String text, Role role, UserStatus status) {
		return (root, query, cb) -> {
			List<Predicate> p = new ArrayList<>();
			if (text != null && !text.isBlank()) {
				String like = "%" + text.trim().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
				p.add(cb.or(cb.like(root.get("email"), like, '\\'), cb.like(cb.lower(root.get("fullName")), like, '\\')));
			}
			if (role != null) {
				p.add(cb.equal(root.get("role"), role));
			}
			if (status != null) {
				p.add(cb.equal(root.get("status"), status));
			}
			return cb.and(p.toArray(Predicate[]::new));
		};
	}

}
