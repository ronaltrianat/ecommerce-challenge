package com.thomasgreg.ecommerce.orders.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A line of an order. Name, SKU and unit price are copied (snapshot): later catalog edits never rewrite history. */
@Entity
@Table(name = "order_item")
public class OrderItem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "product_id", nullable = false)
	private Long productId;

	@Column(name = "sku_snapshot", nullable = false)
	private String skuSnapshot;

	@Column(name = "name_snapshot", nullable = false)
	private String nameSnapshot;

	@Column(name = "unit_price", nullable = false)
	private BigDecimal unitPrice;

	@Column(nullable = false)
	private int quantity;

	@Column(name = "line_subtotal", nullable = false)
	private BigDecimal lineSubtotal;

	protected OrderItem() {
	}

	public OrderItem(long productId, String sku, String name, BigDecimal unitPrice, int quantity) {
		this.productId = productId;
		this.skuSnapshot = sku;
		this.nameSnapshot = name;
		this.unitPrice = unitPrice;
		this.quantity = quantity;
		this.lineSubtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
	}

	public Long getProductId() {
		return productId;
	}

	public String getSkuSnapshot() {
		return skuSnapshot;
	}

	public String getNameSnapshot() {
		return nameSnapshot;
	}

	public BigDecimal getUnitPrice() {
		return unitPrice;
	}

	public int getQuantity() {
		return quantity;
	}

	public BigDecimal getLineSubtotal() {
		return lineSubtotal;
	}

}
