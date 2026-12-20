package com.thomasgreg.ecommerce.inventory.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.thomasgreg.ecommerce.inventory.application.InventoryAdmin;
import com.thomasgreg.ecommerce.inventory.application.InventoryQueryService;
import com.thomasgreg.ecommerce.inventory.application.InventoryQueryService.MovementRow;
import com.thomasgreg.ecommerce.inventory.application.InventoryQueryService.StockRow;
import com.thomasgreg.ecommerce.shared.BusinessRuleException;
import com.thomasgreg.ecommerce.shared.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/inventory")
@Tag(name = "Inventory")
@PreAuthorize("hasRole('ADMIN')")
class InventoryController {

	record AdjustmentRequest(@NotNull @Min(-1_000_000) @Max(1_000_000) Integer delta, @Size(max = 200) String note) {
	}

	record StockResponse(long productId, int quantityOnHand) {
	}

	private final InventoryQueryService queries;
	private final InventoryAdmin admin;

	InventoryController(InventoryQueryService queries, InventoryAdmin admin) {
		this.queries = queries;
		this.admin = admin;
	}

	@GetMapping
	@Operation(summary = "Stock per product, lowest first", description = "lowStock=true keeps products at or under the threshold.")
	PageResponse<StockRow> list(@RequestParam(required = false) String q,
			@RequestParam(defaultValue = "false") boolean lowStock, @RequestParam(defaultValue = "5") @Min(0) int threshold,
			@RequestParam(defaultValue = "0") @Min(0) int page, @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return queries.list(q, lowStock, threshold, page, size);
	}

	@GetMapping("/{productId}")
	StockRow get(@PathVariable long productId) {
		return queries.get(productId);
	}

	@GetMapping("/{productId}/movements")
	@Operation(summary = "Kardex: every stock change of the product, newest first")
	PageResponse<MovementRow> movements(@PathVariable long productId, @RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return queries.movements(productId, page, size);
	}

	@PostMapping("/{productId}/adjustments")
	@Operation(summary = "Add or remove units manually", description = "A positive or negative delta. Stock never goes below zero.")
	StockResponse adjust(@PathVariable long productId, @Valid @RequestBody AdjustmentRequest request) {
		if (request.delta() == 0) {
			throw new BusinessRuleException("zero_adjustment", "The adjustment must not be zero.");
		}
		return new StockResponse(productId, admin.adjust(productId, request.delta(), request.note()));
	}

}
