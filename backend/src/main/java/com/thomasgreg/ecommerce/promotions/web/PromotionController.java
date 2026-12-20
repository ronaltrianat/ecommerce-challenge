package com.thomasgreg.ecommerce.promotions.web;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.thomasgreg.ecommerce.promotions.api.PricingService;
import com.thomasgreg.ecommerce.promotions.api.PromotionTerms;
import com.thomasgreg.ecommerce.promotions.application.PromotionService;
import com.thomasgreg.ecommerce.promotions.application.PromotionService.PromotionData;
import com.thomasgreg.ecommerce.promotions.domain.Promotion;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/promotions")
@Tag(name = "Promotions")
class PromotionController {

	record PromotionRequest(
			@NotBlank @Size(max = 120) String name,
			@NotNull Instant startsAt,
			@NotNull Instant endsAt,
			@NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal basePct,
			@NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal randomPct,
			@NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal frequentBonusPct,
			@NotNull @Min(1) Integer frequentMinOrders,
			@NotNull @Min(1) Integer frequentWindowDays,
			@NotNull Boolean active,
			Long version) {

		PromotionData toData() {
			return new PromotionData(name, startsAt, endsAt, basePct, randomPct, frequentBonusPct, frequentMinOrders,
					frequentWindowDays, active);
		}
	}

	record PromotionResponse(Long id, String name, Instant startsAt, Instant endsAt, BigDecimal basePct,
			BigDecimal randomPct, BigDecimal frequentBonusPct, int frequentMinOrders, int frequentWindowDays,
			boolean active, Long version, boolean inForceNow) {

		static PromotionResponse from(Promotion p, Instant now) {
			return new PromotionResponse(p.getId(), p.getName(), p.getStartsAt(), p.getEndsAt(), p.getBasePct(),
					p.getRandomPct(), p.getFrequentBonusPct(), p.getFrequentMinOrders(), p.getFrequentWindowDays(),
					p.isActive(), p.getVersion(), p.isActive() && p.terms().contains(now));
		}
	}

	private final PromotionService service;
	private final PricingService pricing;
	private final Clock clock;

	PromotionController(PromotionService service, PricingService pricing, Clock clock) {
		this.service = service;
		this.pricing = pricing;
		this.clock = clock;
	}

	@GetMapping
	@PreAuthorize("hasRole('ADMIN')")
	List<PromotionResponse> list() {
		Instant now = clock.instant();
		return service.list().stream().map(p -> PromotionResponse.from(p, now)).toList();
	}

	@GetMapping("/active")
	@Operation(summary = "The promotion in force right now", description = "204 when there is none. Lets the UI show the current rules.",
			responses = { @ApiResponse(responseCode = "200", description = "The terms in force", content = @io.swagger.v3.oas.annotations.media.Content(mediaType = "application/json", schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = PromotionTerms.class))),
					@ApiResponse(responseCode = "204", description = "No promotion in force", content = @io.swagger.v3.oas.annotations.media.Content) })
	org.springframework.http.ResponseEntity<PromotionTerms> active() {
		return pricing.activeAt(clock.instant()).map(org.springframework.http.ResponseEntity::ok)
			.orElseGet(() -> org.springframework.http.ResponseEntity.noContent().build());
	}

	@GetMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	PromotionResponse get(@PathVariable long id) {
		return PromotionResponse.from(service.get(id), clock.instant());
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('ADMIN')")
	PromotionResponse create(@Valid @RequestBody PromotionRequest request) {
		return PromotionResponse.from(service.create(request.toData()), clock.instant());
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	PromotionResponse update(@PathVariable long id, @Valid @RequestBody PromotionRequest request) {
		if (request.version() == null) {
			throw new com.thomasgreg.ecommerce.shared.BadRequestException("version_required", "The 'version' you read is required.");
		}
		return PromotionResponse.from(service.update(id, request.toData(), request.version()), clock.instant());
	}

}
