package com.thomasgreg.ecommerce.reporting.web;

import java.time.Instant;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.thomasgreg.ecommerce.reporting.application.ReportService;
import com.thomasgreg.ecommerce.reporting.application.ReportService.ActiveProduct;
import com.thomasgreg.ecommerce.reporting.application.ReportService.TopCustomer;
import com.thomasgreg.ecommerce.reporting.application.ReportService.TopProduct;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports")
@PreAuthorize("hasRole('ADMIN')")
class ReportController {

	private final ReportService service;

	ReportController(ReportService service) {
		this.service = service;
	}

	@GetMapping("/active-products")
	@Operation(summary = "Active products with their current stock")
	List<ActiveProduct> activeProducts() {
		return service.activeProducts();
	}

	@GetMapping("/top-products")
	@Operation(summary = "Top best-selling products (by units)", description = "Cancelled orders are excluded. Optional period [from, to).")
	List<TopProduct> topProducts(@RequestParam(defaultValue = "5") @Min(1) @Max(50) int limit,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
		return service.topProducts(limit, from, to);
	}

	@GetMapping("/top-customers")
	@Operation(summary = "Top frequent customers (by number of orders)", description = "Cancelled orders are excluded. Optional period [from, to).")
	List<TopCustomer> topCustomers(@RequestParam(defaultValue = "5") @Min(1) @Max(50) int limit,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
		return service.topCustomers(limit, from, to);
	}

}
