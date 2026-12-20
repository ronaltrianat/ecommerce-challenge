package com.thomasgreg.ecommerce.shared;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Only API-level field names that are explicitly allowed can be sorted on, so clients cannot sort by
 * arbitrary columns (information leak, slow unindexed sorts) or break the query with unknown names.
 */
public final class SortWhitelist {

	private final Map<String, String> allowed;
	private final Sort defaultSort;

	/** @param allowed API field name to entity property name */
	public SortWhitelist(Map<String, String> allowed, Sort defaultSort) {
		this.allowed = allowed;
		this.defaultSort = defaultSort;
	}

	public Pageable apply(Pageable pageable) {
		if (pageable.getSort().isUnsorted()) {
			return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), defaultSort);
		}
		List<Sort.Order> orders = new ArrayList<>();
		for (Sort.Order order : pageable.getSort()) {
			String property = allowed.get(order.getProperty());
			if (property == null) {
				throw new BadRequestException("invalid_sort",
						"Cannot sort by '" + order.getProperty() + "'. Allowed: " + String.join(", ", allowed.keySet()));
			}
			orders.add(new Sort.Order(order.getDirection(), property));
		}
		return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(orders));
	}

}
