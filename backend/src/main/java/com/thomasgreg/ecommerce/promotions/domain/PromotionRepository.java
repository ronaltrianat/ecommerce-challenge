package com.thomasgreg.ecommerce.promotions.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PromotionRepository extends JpaRepository<Promotion, Long> {

	@Query("select p from Promotion p where p.active = true and p.startsAt <= :now and p.endsAt > :now")
	Optional<Promotion> findActiveAt(@Param("now") Instant now);

	/** Active promotions whose window intersects [starts, ends), ignoring the one being edited. */
	@Query("select p from Promotion p where p.active = true and p.startsAt < :ends and p.endsAt > :starts and p.id <> :excludeId")
	List<Promotion> findOverlapping(@Param("starts") Instant starts, @Param("ends") Instant ends, @Param("excludeId") long excludeId);

	List<Promotion> findAllByOrderByStartsAtDesc();

}
