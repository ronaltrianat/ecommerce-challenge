package com.thomasgreg.ecommerce.audit.web;

import java.time.Instant;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.thomasgreg.ecommerce.audit.application.AuditQueryService;
import com.thomasgreg.ecommerce.audit.application.AuditQueryService.AuditEntry;
import com.thomasgreg.ecommerce.audit.application.AuditQueryService.Filter;
import com.thomasgreg.ecommerce.shared.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/v1/audit-logs")
@Tag(name = "Audit")
@PreAuthorize("hasRole('ADMIN')")
class AuditController {

	private final AuditQueryService service;

	AuditController(AuditQueryService service) {
		this.service = service;
	}

	@GetMapping
	@Operation(summary = "Search the audit trail (newest first). The trail is append-only.")
	PageResponse<AuditEntry> search(@RequestParam(required = false) Long actorId,
			@RequestParam(required = false) String action, @RequestParam(required = false) String entityType,
			@RequestParam(required = false) String entityId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return service.search(new Filter(actorId, action, entityType, entityId, from, to), page, size);
	}

}
