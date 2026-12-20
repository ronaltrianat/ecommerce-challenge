package com.thomasgreg.ecommerce.promotions.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.thomasgreg.ecommerce.promotions.domain.Promotion;
import com.thomasgreg.ecommerce.promotions.domain.PromotionRepository;
import com.thomasgreg.ecommerce.shared.AuditEvent;
import com.thomasgreg.ecommerce.shared.BusinessRuleException;
import com.thomasgreg.ecommerce.shared.ConflictException;
import com.thomasgreg.ecommerce.shared.NotFoundException;

@Service
public class PromotionService {

	/** Input for creating or replacing a promotion. */
	public record PromotionData(String name, Instant startsAt, Instant endsAt, BigDecimal basePct, BigDecimal randomPct,
			BigDecimal frequentBonusPct, int frequentMinOrders, int frequentWindowDays, boolean active) {
	}

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private final PromotionRepository promotions;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	PromotionService(PromotionRepository promotions, ApplicationEventPublisher events, Clock clock) {
		this.promotions = promotions;
		this.events = events;
		this.clock = clock;
	}

	@Transactional
	public Promotion create(PromotionData d) {
		validate(d, -1);
		Promotion p = promotions.saveAndFlush(Promotion.create(d.name(), d.startsAt(), d.endsAt(), d.basePct(), d.randomPct(),
				d.frequentBonusPct(), d.frequentMinOrders(), d.frequentWindowDays(), d.active(), clock.instant()));
		events.publishEvent(AuditEvent.of("PROMOTION_CREATED", "Promotion", p.getId(), p.snapshot()));
		return p;
	}

	@Transactional
	public Promotion update(long id, PromotionData d, long expectedVersion) {
		Promotion p = promotions.findById(id).orElseThrow(PromotionService::notFound);
		if (!Long.valueOf(expectedVersion).equals(p.getVersion())) {
			throw new ConflictException("concurrent_modification", "The promotion was modified by someone else. Reload it and try again.");
		}
		validate(d, id);
		Map<String, Object> before = p.snapshot();
		p.apply(d.name(), d.startsAt(), d.endsAt(), d.basePct(), d.randomPct(), d.frequentBonusPct(), d.frequentMinOrders(),
				d.frequentWindowDays(), d.active(), clock.instant());
		promotions.flush();
		Map<String, Object> change = new LinkedHashMap<>();
		change.put("before", before);
		change.put("after", p.snapshot());
		events.publishEvent(AuditEvent.of("PROMOTION_UPDATED", "Promotion", id, change));
		return p;
	}

	@Transactional(readOnly = true)
	public List<Promotion> list() {
		return promotions.findAllByOrderByStartsAtDesc();
	}

	@Transactional(readOnly = true)
	public Promotion get(long id) {
		return promotions.findById(id).orElseThrow(PromotionService::notFound);
	}

	private void validate(PromotionData d, long excludeId) {
		if (!d.endsAt().isAfter(d.startsAt())) {
			throw new BusinessRuleException("invalid_window", "The end of the window must be after its start.");
		}
		if (d.basePct().max(d.randomPct()).add(d.frequentBonusPct()).compareTo(HUNDRED) > 0) {
			throw new BusinessRuleException("discount_over_100",
					"The largest base discount plus the frequent-customer bonus cannot exceed 100 %.");
		}
		if (d.active() && !promotions.findOverlapping(d.startsAt(), d.endsAt(), excludeId).isEmpty()) {
			throw new ConflictException("promotion_overlap", "Another active promotion overlaps this time window.");
		}
	}

	private static NotFoundException notFound() {
		return new NotFoundException("promotion_not_found", "Promotion not found.");
	}

}
