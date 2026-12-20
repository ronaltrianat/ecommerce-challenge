package com.thomasgreg.ecommerce.orders.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.thomasgreg.ecommerce.promotions.api.PricingResult;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Entity name is "CustomerOrder" so JPQL never trips over the reserved word ORDER. */
@Entity(name = "CustomerOrder")
@Table(name = "orders")
public class Order {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "customer_id", nullable = false, updatable = false)
	private Long customerId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private OrderStatus status;

	@Enumerated(EnumType.STRING)
	@Column(name = "order_type", nullable = false, updatable = false)
	private OrderType type;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "promotion_id", updatable = false)
	private Long promotionId;

	@Column(name = "frequent_customer", nullable = false, updatable = false)
	private boolean frequentCustomer;

	@Column(nullable = false, updatable = false)
	private BigDecimal subtotal;

	@Column(name = "discount_total", nullable = false, updatable = false)
	private BigDecimal discountTotal;

	@Column(nullable = false, updatable = false)
	private BigDecimal total;

	@Column(name = "idempotency_key", nullable = false, updatable = false)
	private UUID idempotencyKey;

	@Column(name = "request_hash", nullable = false, updatable = false)
	private String requestHash;

	@Version
	private Long version;

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
	@JoinColumn(name = "order_id", nullable = false, updatable = false)
	private List<OrderItem> items = new ArrayList<>();

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
	@JoinColumn(name = "order_id", nullable = false, updatable = false)
	private List<OrderDiscount> discounts = new ArrayList<>();

	protected Order() {
	}

	/** Creates an order exactly as priced: the stored amounts are the ones the customer was shown. */
	public static Order place(long customerId, OrderType type, Instant now, PricingResult price, UUID idempotencyKey,
			String requestHash, List<OrderItem> items) {
		Order o = new Order();
		o.customerId = customerId;
		o.status = OrderStatus.PLACED;
		o.type = type;
		o.createdAt = now;
		o.promotionId = price.promotionId();
		o.frequentCustomer = price.frequentCustomer();
		o.subtotal = price.subtotal();
		o.discountTotal = price.discountTotal();
		o.total = price.total();
		o.idempotencyKey = idempotencyKey;
		o.requestHash = requestHash;
		o.items.addAll(items);
		price.discounts().forEach(d -> o.discounts.add(new OrderDiscount(d.ruleCode(), d.percent(), d.amount())));
		return o;
	}

	public void cancel() {
		this.status = OrderStatus.CANCELLED;
	}

	public boolean isCancelled() {
		return status == OrderStatus.CANCELLED;
	}

	public Long getId() {
		return id;
	}

	public Long getCustomerId() {
		return customerId;
	}

	public OrderStatus getStatus() {
		return status;
	}

	public OrderType getType() {
		return type;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Long getPromotionId() {
		return promotionId;
	}

	public boolean isFrequentCustomer() {
		return frequentCustomer;
	}

	public BigDecimal getSubtotal() {
		return subtotal;
	}

	public BigDecimal getDiscountTotal() {
		return discountTotal;
	}

	public BigDecimal getTotal() {
		return total;
	}

	public UUID getIdempotencyKey() {
		return idempotencyKey;
	}

	public String getRequestHash() {
		return requestHash;
	}

	public Long getVersion() {
		return version;
	}

	public List<OrderItem> getItems() {
		return items;
	}

	public List<OrderDiscount> getDiscounts() {
		return discounts;
	}

}
