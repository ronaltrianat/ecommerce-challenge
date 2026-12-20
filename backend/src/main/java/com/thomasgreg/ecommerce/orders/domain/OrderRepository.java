package com.thomasgreg.ecommerce.orders.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OrderRepository extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {

	Optional<Order> findByCustomerIdAndIdempotencyKey(Long customerId, UUID idempotencyKey);

	/** Orders of a customer in [from, to) whose status is not the given one (used to exclude CANCELLED). */
	long countByCustomerIdAndStatusNotAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(Long customerId, OrderStatus status,
			Instant from, Instant to);

}
