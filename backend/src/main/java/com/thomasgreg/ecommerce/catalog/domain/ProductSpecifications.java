package com.thomasgreg.ecommerce.catalog.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.Predicate;

/** Composable search filters built with the JPA Criteria API (type-safe, no string concatenation). */
public final class ProductSpecifications {

	private ProductSpecifications() {
	}

	public static Specification<Product> matching(ProductSearchCriteria c) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			if (c.text() != null && !c.text().isBlank()) {
				String like = "%" + escape(c.text().trim().toLowerCase(Locale.ROOT)) + "%";
				predicates.add(cb.or(cb.like(cb.lower(root.get("name")), like, '\\'),
						cb.like(cb.lower(root.get("sku")), like, '\\')));
			}
			if (c.categoryId() != null) {
				predicates.add(cb.equal(root.get("categoryId"), c.categoryId()));
			}
			if (c.minPrice() != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("price"), c.minPrice()));
			}
			if (c.maxPrice() != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("price"), c.maxPrice()));
			}
			if (c.active() != null) {
				predicates.add(cb.equal(root.get("active"), c.active()));
			}
			if (c.createdFrom() != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), c.createdFrom()));
			}
			if (c.createdTo() != null) {
				predicates.add(cb.lessThan(root.get("createdAt"), c.createdTo()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

	/** Escapes LIKE wildcards so '50%' is searched literally. */
	private static String escape(String s) {
		return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
