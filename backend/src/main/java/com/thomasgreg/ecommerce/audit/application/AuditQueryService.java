package com.thomasgreg.ecommerce.audit.application;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.thomasgreg.ecommerce.shared.Jdbc;
import com.thomasgreg.ecommerce.shared.PageResponse;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AuditQueryService {

	/** One row of the audit trail. {@code details} is a JSON object (e.g. before/after of an update), or null. */
	public record AuditEntry(long id, Instant occurredAt, Long actorId, String actorName, String action,
			String entityType, String entityId, JsonNode details, String requestId) {
	}

	/** Optional filters; null means "any". */
	public record Filter(Long actorId, String action, String entityType, String entityId, Instant from, Instant to) {
	}

	private final JdbcClient jdbc;
	private final JsonMapper json;

	AuditQueryService(JdbcClient jdbc, JsonMapper json) {
		this.jdbc = jdbc;
		this.json = json;
	}

	@Transactional(readOnly = true)
	public PageResponse<AuditEntry> search(Filter f, int page, int size) {
		StringBuilder where = new StringBuilder(" WHERE 1 = 1");
		Map<String, Object> params = new HashMap<>();
		if (f.actorId() != null) {
			where.append(" AND actor_id = :actorId");
			params.put("actorId", f.actorId());
		}
		if (f.action() != null) {
			where.append(" AND action = :action");
			params.put("action", f.action());
		}
		if (f.entityType() != null) {
			where.append(" AND entity_type = :entityType");
			params.put("entityType", f.entityType());
		}
		if (f.entityId() != null) {
			where.append(" AND entity_id = :entityId");
			params.put("entityId", f.entityId());
		}
		if (f.from() != null) {
			where.append(" AND occurred_at >= :from");
			params.put("from", Jdbc.ts(f.from()));
		}
		if (f.to() != null) {
			where.append(" AND occurred_at < :to");
			params.put("to", Jdbc.ts(f.to()));
		}
		long total = jdbc.sql("SELECT count(*) FROM audit_log" + where).params(params).query(Long.class).single();
		params.put("limit", size);
		params.put("offset", (long) page * size);
		List<AuditEntry> rows = jdbc.sql("""
				SELECT id, occurred_at, actor_id, actor_name, action, entity_type, entity_id, details::text AS details, request_id
				FROM audit_log""" + where + " ORDER BY occurred_at DESC, id DESC LIMIT :limit OFFSET :offset")
			.params(params)
			.query((rs, n) -> new AuditEntry(rs.getLong("id"), Jdbc.instant(rs, "occurred_at"),
					(Long) rs.getObject("actor_id"), rs.getString("actor_name"), rs.getString("action"),
					rs.getString("entity_type"), rs.getString("entity_id"),
					rs.getString("details") == null ? null : json.readTree(rs.getString("details")),
					rs.getString("request_id")))
			.list();
		return PageResponse.of(rows, page, size, total);
	}

}
