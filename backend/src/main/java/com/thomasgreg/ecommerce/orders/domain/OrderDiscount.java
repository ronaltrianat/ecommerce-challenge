package com.thomasgreg.ecommerce.orders.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One rule that reduced the price of the order, kept so the discount can always be explained. */
@Entity
@Table(name = "order_discount")
public class OrderDiscount {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "rule_code", nullable = false)
	private String ruleCode;

	@Column(nullable = false)
	private BigDecimal percent;

	@Column(nullable = false)
	private BigDecimal amount;

	protected OrderDiscount() {
	}

	public OrderDiscount(String ruleCode, BigDecimal percent, BigDecimal amount) {
		this.ruleCode = ruleCode;
		this.percent = percent;
		this.amount = amount;
	}

	public String getRuleCode() {
		return ruleCode;
	}

	public BigDecimal getPercent() {
		return percent;
	}

	public BigDecimal getAmount() {
		return amount;
	}

}
