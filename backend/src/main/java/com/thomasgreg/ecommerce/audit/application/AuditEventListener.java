package com.thomasgreg.ecommerce.audit.application;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.thomasgreg.ecommerce.shared.AuditEvent;

/** Routes each audit event to the right transactional behaviour. */
@Component
class AuditEventListener {

	private final AuditWriter writer;

	AuditEventListener(AuditWriter writer) {
		this.writer = writer;
	}

	@TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
	void onBusinessEvent(AuditEvent event) {
		if (!event.independent()) {
			writer.write(event);
		}
	}

	@EventListener
	void onIndependentEvent(AuditEvent event) {
		if (event.independent()) {
			writer.writeIndependent(event);
		}
	}

}
