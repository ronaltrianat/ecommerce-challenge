package com.thomasgreg.ecommerce.catalog.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "product")
public class Product {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, updatable = false)
	private String sku;

	@Column(nullable = false)
	private String name;

	private String description;

	@Column(name = "category_id")
	private Long categoryId;

	@Column(nullable = false)
	private BigDecimal price;

	@Column(nullable = false)
	private boolean active;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	/** Optimistic lock: two admins editing the same product cannot silently overwrite each other. */
	@Version
	private Long version;

	protected Product() {
	}

	public static Product create(String sku, String name, String description, Long categoryId, BigDecimal price,
			boolean active, Instant now) {
		Product p = new Product();
		p.sku = sku.trim().toUpperCase(java.util.Locale.ROOT);
		p.name = name.trim();
		p.description = description;
		p.categoryId = categoryId;
		p.price = price;
		p.active = active;
		p.createdAt = now;
		p.updatedAt = now;
		return p;
	}

	public void update(String name, String description, Long categoryId, BigDecimal price, Instant now) {
		this.name = name.trim();
		this.description = description;
		this.categoryId = categoryId;
		this.price = price;
		this.updatedAt = now;
	}

	public void setActive(boolean active, Instant now) {
		this.active = active;
		this.updatedAt = now;
	}

	/** Plain values for the audit trail (before/after). */
	public Map<String, Object> snapshot() {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("sku", sku);
		m.put("name", name);
		m.put("description", description);
		m.put("categoryId", categoryId);
		m.put("price", price);
		m.put("active", active);
		return m;
	}

	public Long getId() {
		return id;
	}

	public String getSku() {
		return sku;
	}

	public String getName() {
		return name;
	}

	public String getDescription() {
		return description;
	}

	public Long getCategoryId() {
		return categoryId;
	}

	public BigDecimal getPrice() {
		return price;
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
