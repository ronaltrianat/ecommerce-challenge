package com.thomasgreg.ecommerce.reporting.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.thomasgreg.ecommerce.shared.Jdbc;

/**
 * Read side of the system: plain SQL over the tables, with no entities and no dependency on other modules.
 * Cancelled orders never count. Every ranking has explicit tie-breakers, so the top 5 is deterministic.
 */
@Service
public class ReportService {

	public record ActiveProduct(long id, String sku, String name, BigDecimal price, int stock) {
	}

	public record TopProduct(long productId, String sku, String name, long unitsSold, BigDecimal grossRevenue) {
	}

	public record TopCustomer(long customerId, String fullName, String email, long orders, BigDecimal totalSpent) {
	}

	private final JdbcClient jdbc;

	ReportService(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Transactional(readOnly = true)
	public List<ActiveProduct> activeProducts() {
		return jdbc.sql("""
				SELECT p.id, p.sku, p.name, p.price, COALESCE(i.quantity_on_hand, 0) AS stock
				FROM product p LEFT JOIN inventory i ON i.product_id = p.id
				WHERE p.active
				ORDER BY p.name, p.id""")
			.query((rs, n) -> new ActiveProduct(rs.getLong("id"), rs.getString("sku"), rs.getString("name"),
					rs.getBigDecimal("price"), rs.getInt("stock")))
			.list();
	}

	/** Best sellers by units sold; ties broken by gross revenue (before discounts) and then by id. */
	@Transactional(readOnly = true)
	public List<TopProduct> topProducts(int limit, Instant from, Instant to) {
		Map<String, Object> params = new HashMap<>();
		String period = period(from, to, params);
		params.put("limit", limit);
		return jdbc.sql("""
				SELECT p.id, p.sku, p.name, SUM(oi.quantity) AS units, SUM(oi.line_subtotal) AS revenue
				FROM order_item oi
				JOIN orders o ON o.id = oi.order_id
				JOIN product p ON p.id = oi.product_id
				WHERE o.status <> 'CANCELLED'""" + period + """
				 GROUP BY p.id, p.sku, p.name
				ORDER BY units DESC, revenue DESC, p.id
				LIMIT :limit""")
			.params(params)
			.query((rs, n) -> new TopProduct(rs.getLong("id"), rs.getString("sku"), rs.getString("name"), rs.getLong("units"),
					rs.getBigDecimal("revenue")))
			.list();
	}

	/** Most frequent customers by number of orders; ties broken by total spent and then by id. */
	@Transactional(readOnly = true)
	public List<TopCustomer> topCustomers(int limit, Instant from, Instant to) {
		Map<String, Object> params = new HashMap<>();
		String period = period(from, to, params);
		params.put("limit", limit);
		return jdbc.sql("""
				SELECT u.id, u.full_name, u.email, COUNT(*) AS orders_count, SUM(o.total) AS spent
				FROM orders o JOIN app_user u ON u.id = o.customer_id
				WHERE o.status <> 'CANCELLED'""" + period + """
				 GROUP BY u.id, u.full_name, u.email
				ORDER BY orders_count DESC, spent DESC, u.id
				LIMIT :limit""")
			.params(params)
			.query((rs, n) -> new TopCustomer(rs.getLong("id"), rs.getString("full_name"), rs.getString("email"),
					rs.getLong("orders_count"), rs.getBigDecimal("spent")))
			.list();
	}

	private static String period(Instant from, Instant to, Map<String, Object> params) {
		StringBuilder sql = new StringBuilder();
		if (from != null) {
			sql.append(" AND o.created_at >= :from");
			params.put("from", Jdbc.ts(from));
		}
		if (to != null) {
			sql.append(" AND o.created_at < :to");
			params.put("to", Jdbc.ts(to));
		}
		return sql.toString();
	}

}
