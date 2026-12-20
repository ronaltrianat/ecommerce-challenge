package com.thomasgreg.ecommerce.orders.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.thomasgreg.ecommerce.orders.domain.Order;
import com.thomasgreg.ecommerce.promotions.api.PricingResult;

/** Read models returned by the order use cases. */
public final class OrderViews {

	private OrderViews() {
	}

	public record ItemView(Long productId, String sku, String name, BigDecimal unitPrice, int quantity, BigDecimal lineSubtotal) {
	}

	public record DiscountView(String ruleCode, BigDecimal percent, BigDecimal amount) {
	}

	public record OrderView(Long id, Long customerId, String status, String type, Instant createdAt, Long promotionId,
			boolean frequentCustomer, BigDecimal subtotal, BigDecimal discountTotal, BigDecimal total, List<ItemView> items,
			List<DiscountView> discounts, Long version) {

		static OrderView from(Order o) {
			return new OrderView(o.getId(), o.getCustomerId(), o.getStatus().name(), o.getType().name(), o.getCreatedAt(),
					o.getPromotionId(), o.isFrequentCustomer(), o.getSubtotal(), o.getDiscountTotal(), o.getTotal(),
					o.getItems().stream().map(i -> new ItemView(i.getProductId(), i.getSkuSnapshot(), i.getNameSnapshot(),
							i.getUnitPrice(), i.getQuantity(), i.getLineSubtotal())).toList(),
					o.getDiscounts().stream().map(d -> new DiscountView(d.getRuleCode(), d.getPercent(), d.getAmount())).toList(),
					o.getVersion());
		}
	}

	/** An order in a list: no lines, so listing never loads them. */
	public record OrderSummary(Long id, Long customerId, String status, String type, Instant createdAt, BigDecimal subtotal,
			BigDecimal discountTotal, BigDecimal total) {

		static OrderSummary from(Order o) {
			return new OrderSummary(o.getId(), o.getCustomerId(), o.getStatus().name(), o.getType().name(), o.getCreatedAt(),
					o.getSubtotal(), o.getDiscountTotal(), o.getTotal());
		}
	}

	/** Result of placing an order; {@code replayed} is true when the idempotency key had already been used. */
	public record PlacedOrder(OrderView order, boolean replayed) {
	}

	/** A price calculation that was not saved. */
	public record QuoteView(List<ItemView> items, PricingResult pricing) {
	}

}
