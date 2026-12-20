package com.thomasgreg.ecommerce.audit.application;

import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.thomasgreg.ecommerce.shared.AuditEvent;
import com.thomasgreg.ecommerce.shared.RequestIdFilter;

import tools.jackson.databind.json.JsonMapper;

@Component
class AuditWriter {

	private final JdbcClient jdbc;
	private final JsonMapper json;

	AuditWriter(JdbcClient jdbc, JsonMapper json) {
		this.jdbc = jdbc;
		this.json = json;
	}

	/** Joins the caller's transaction: the audit row commits or rolls back with the business change. */
	@Transactional(propagation = Propagation.MANDATORY)
	void write(AuditEvent event) {
		insert(event);
	}

	/** Own transaction: survives the rollback of the operation that produced it. */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	void writeIndependent(AuditEvent event) {
		insert(event);
	}

	private void insert(AuditEvent e) {
		String details = e.details() == null ? null : json.writeValueAsString(e.details());
		jdbc.sql("""
				INSERT INTO audit_log (actor_id, actor_name, action, entity_type, entity_id, details, request_id)
				VALUES (:actorId, :actorName, :action, :entityType, :entityId, CAST(:details AS jsonb), :requestId)""")
			.param("actorId", e.actorId())
			.param("actorName", e.actorName())
			.param("action", e.action())
			.param("entityType", e.entityType())
			.param("entityId", e.entityId())
			.param("details", details)
			.param("requestId", MDC.get(RequestIdFilter.MDC_KEY))
			.update();
	}

}
