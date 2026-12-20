package com.thomasgreg.ecommerce.inventory.application;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.thomasgreg.ecommerce.shared.Jdbc;
import com.thomasgreg.ecommerce.shared.NotFoundException;
import com.thomasgreg.ecommerce.shared.PageResponse;

/** Read model: joins the product table for names. Reads only, so the module boundary stays intact for writes. */
@Service
public class InventoryQueryService {

	public record StockRow(long productId, String sku, String name, boolean active, int quantityOnHand, Instant updatedAt) {
	}

	public record MovementRow(long id, int delta, String reason, Long orderId, Long actorId, int resultingQty, Instant createdAt) {
	}

	private final JdbcClient jdbc;

	InventoryQueryService(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Transactional(readOnly = true)
	public PageResponse<StockRow> list(String text, boolean lowStockOnly, int threshold, int page, int size) {
		StringBuilder where = new StringBuilder(" WHERE 1 = 1");
		Map<String, Object> params = new HashMap<>();
		if (text != null && !text.isBlank()) {
			where.append(" AND (lower(p.name) LIKE :q ESCAPE '\\' OR lower(p.sku) LIKE :q ESCAPE '\\')");
			params.put("q", "%" + Jdbc.likeEscape(text.trim().toLowerCase(java.util.Locale.ROOT)) + "%");
		}
		if (lowStockOnly) {
			where.append(" AND i.quantity_on_hand <= :threshold");
			params.put("threshold", threshold);
		}
		String from = " FROM inventory i JOIN product p ON p.id = i.product_id";
		long total = jdbc.sql("SELECT count(*)" + from + where).params(params).query(Long.class).single();
		params.put("limit", size);
		params.put("offset", (long) page * size);
		List<StockRow> rows = jdbc.sql("SELECT p.id, p.sku, p.name, p.active, i.quantity_on_hand, i.updated_at" + from + where
				+ " ORDER BY i.quantity_on_hand, p.name, p.id LIMIT :limit OFFSET :offset")
			.params(params)
			.query((rs, n) -> new StockRow(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getBoolean(4), rs.getInt(5),
					Jdbc.instant(rs, "updated_at")))
			.list();
		return PageResponse.of(rows, page, size, total);
	}

	@Transactional(readOnly = true)
	public StockRow get(long productId) {
		return jdbc.sql("""
				SELECT p.id, p.sku, p.name, p.active, i.quantity_on_hand, i.updated_at
				FROM inventory i JOIN product p ON p.id = i.product_id WHERE p.id = :id""")
			.param("id", productId)
			.query((rs, n) -> new StockRow(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getBoolean(4), rs.getInt(5),
					Jdbc.instant(rs, "updated_at")))
			.optional().orElseThrow(() -> new NotFoundException("stock_not_found", "No stock record for this product."));
	}

	@Transactional(readOnly = true)
	public PageResponse<MovementRow> movements(long productId, int page, int size) {
		long total = jdbc.sql("SELECT count(*) FROM inventory_movement WHERE product_id = :id").param("id", productId)
			.query(Long.class).single();
		List<MovementRow> rows = jdbc.sql("""
				SELECT id, delta, reason, order_id, actor_id, resulting_qty, created_at FROM inventory_movement
				WHERE product_id = :id ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset""")
			.param("id", productId).param("limit", size).param("offset", (long) page * size)
			.query((rs, n) -> new MovementRow(rs.getLong(1), rs.getInt(2), rs.getString(3), (Long) rs.getObject(4),
					(Long) rs.getObject(5), rs.getInt(6), Jdbc.instant(rs, "created_at")))
			.list();
		return PageResponse.of(rows, page, size, total);
	}

}
