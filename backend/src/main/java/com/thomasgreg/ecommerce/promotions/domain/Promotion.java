package com.thomasgreg.ecommerce.promotions.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import com.thomasgreg.ecommerce.promotions.api.PromotionTerms;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "promotion")
public class Promotion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private String name;

	@Column(name = "starts_at", nullable = false)
	private Instant startsAt;

	@Column(name = "ends_at", nullable = false)
	private Instant endsAt;

	@Column(name = "base_pct", nullable = false)
	private BigDecimal basePct;

	@Column(name = "random_pct", nullable = false)
	private BigDecimal randomPct;

	@Column(name = "frequent_bonus_pct", nullable = false)
	private BigDecimal frequentBonusPct;

	@Column(name = "frequent_min_orders", nullable = false)
	private int frequentMinOrders;

	@Column(name = "frequent_window_days", nullable = false)
	private int frequentWindowDays;

	@Column(nullable = false)
	private boolean active;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected Promotion() {
	}

	public static Promotion create(String name, Instant startsAt, Instant endsAt, BigDecimal basePct, BigDecimal randomPct,
			BigDecimal frequentBonusPct, int frequentMinOrders, int frequentWindowDays, boolean active, Instant now) {
		Promotion p = new Promotion();
		p.createdAt = now;
		p.apply(name, startsAt, endsAt, basePct, randomPct, frequentBonusPct, frequentMinOrders, frequentWindowDays, active, now);
		return p;
	}

	public void apply(String name, Instant startsAt, Instant endsAt, BigDecimal basePct, BigDecimal randomPct,
			BigDecimal frequentBonusPct, int frequentMinOrders, int frequentWindowDays, boolean active, Instant now) {
		this.name = name.trim();
		this.startsAt = startsAt;
		this.endsAt = endsAt;
		this.basePct = basePct;
		this.randomPct = randomPct;
		this.frequentBonusPct = frequentBonusPct;
		this.frequentMinOrders = frequentMinOrders;
		this.frequentWindowDays = frequentWindowDays;
		this.active = active;
		this.updatedAt = now;
	}

	public PromotionTerms terms() {
		return new PromotionTerms(id, startsAt, endsAt, basePct, randomPct, frequentBonusPct, frequentMinOrders,
				frequentWindowDays);
	}

	public Map<String, Object> snapshot() {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("name", name);
		m.put("startsAt", startsAt);
		m.put("endsAt", endsAt);
		m.put("basePct", basePct);
		m.put("randomPct", randomPct);
		m.put("frequentBonusPct", frequentBonusPct);
		m.put("frequentMinOrders", frequentMinOrders);
		m.put("frequentWindowDays", frequentWindowDays);
		m.put("active", active);
		return m;
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public Instant getStartsAt() {
		return startsAt;
	}

	public Instant getEndsAt() {
		return endsAt;
	}

	public BigDecimal getBasePct() {
		return basePct;
	}

	public BigDecimal getRandomPct() {
		return randomPct;
	}

	public BigDecimal getFrequentBonusPct() {
		return frequentBonusPct;
	}

	public int getFrequentMinOrders() {
		return frequentMinOrders;
	}

	public int getFrequentWindowDays() {
		return frequentWindowDays;
	}

	public boolean isActive() {
		return active;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public Long getVersion() {
		return version;
	}

}
