package com.thomasgreg.ecommerce.shared;

import java.util.Map;

/**
 * A fact worth keeping in the audit trail. Services publish it with ApplicationEventPublisher.
 * <ul>
 * <li>Normal events are written in the same transaction as the business change (BEFORE_COMMIT), so
 * either both happen or neither does.</li>
 * <li>Independent events (logins) are written in their own transaction, so they stay even if the operation
 * fails. Publish them outside any transaction: inside one, each request would need two connections at once
 * and a burst of requests would exhaust the pool.</li>
 * </ul>
 */
public record AuditEvent(String action, String entityType, String entityId, Map<String, Object> details, Long actorId,
		String actorName, boolean independent) {

	/** Actor is resolved from the current request, if any. */
	public static AuditEvent of(String action, String entityType, Object entityId, Map<String, Object> details) {
		var actor = CurrentUser.get();
		return new AuditEvent(action, entityType, entityId == null ? null : String.valueOf(entityId), details,
				actor.map(CurrentUser.Actor::id).orElse(null), actor.map(CurrentUser.Actor::email).orElse(null), false);
	}

	public static AuditEvent independent(String action, String entityType, Object entityId, Map<String, Object> details,
			Long actorId, String actorName) {
		return new AuditEvent(action, entityType, entityId == null ? null : String.valueOf(entityId), details, actorId,
				actorName, true);
	}

}
