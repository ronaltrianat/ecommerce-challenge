package com.thomasgreg.ecommerce.catalog.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.thomasgreg.ecommerce.catalog.application.ProductService;
import com.thomasgreg.ecommerce.catalog.domain.ProductSearchCriteria;
import com.thomasgreg.ecommerce.catalog.web.ProductDtos.ActiveRequest;
import com.thomasgreg.ecommerce.catalog.web.ProductDtos.CategoryRequest;
import com.thomasgreg.ecommerce.catalog.web.ProductDtos.CategoryResponse;
import com.thomasgreg.ecommerce.catalog.web.ProductDtos.CreateProductRequest;
import com.thomasgreg.ecommerce.catalog.web.ProductDtos.ProductResponse;
import com.thomasgreg.ecommerce.catalog.web.ProductDtos.UpdateProductRequest;
import com.thomasgreg.ecommerce.shared.CurrentUser;
import com.thomasgreg.ecommerce.shared.PageResponse;
import com.thomasgreg.ecommerce.shared.SortWhitelist;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Catalog")
class ProductController {

	private static final SortWhitelist SORT = new SortWhitelist(
			Map.of("name", "name", "price", "price", "sku", "sku", "createdAt", "createdAt"), Sort.by("name", "id"));

	private final ProductService service;

	ProductController(ProductService service) {
		this.service = service;
	}

	@GetMapping("/products")
	@Operation(summary = "Search products",
			description = "Combine any filters. Customers only see active products. sort: name, price, sku, createdAt.")
	PageResponse<ProductResponse> search(@RequestParam(required = false) String q,
			@RequestParam(required = false) Long categoryId, @RequestParam(required = false) BigDecimal minPrice,
			@RequestParam(required = false) BigDecimal maxPrice, @RequestParam(required = false) Boolean active,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdFrom,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdTo,
			@ParameterObject Pageable pageable) {
		boolean admin = CurrentUser.require().admin();
		var criteria = new ProductSearchCriteria(q, categoryId, minPrice, maxPrice, active, createdFrom, createdTo);
		return PageResponse.from(service.search(criteria, SORT.apply(pageable), admin), ProductResponse::from);
	}

	@GetMapping("/products/{id}")
	ProductResponse get(@PathVariable long id) {
		return ProductResponse.from(service.get(id, CurrentUser.require().admin()));
	}

	@PostMapping("/products")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('ADMIN')")
	ProductResponse create(@Valid @RequestBody CreateProductRequest request) {
		boolean active = request.active() == null || request.active();
		int stock = request.initialStock() == null ? 0 : request.initialStock();
		return ProductResponse.from(service.create(request.toData(), active, stock));
	}

	@PutMapping("/products/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	ProductResponse update(@PathVariable long id, @Valid @RequestBody UpdateProductRequest request) {
		var data = new ProductService.ProductData(null, request.name(), request.description(), request.categoryId(),
				request.price());
		return ProductResponse.from(service.update(id, data, request.version()));
	}

	@PatchMapping("/products/{id}/active")
	@PreAuthorize("hasRole('ADMIN')")
	ProductResponse setActive(@PathVariable long id, @Valid @RequestBody ActiveRequest request) {
		return ProductResponse.from(service.setActive(id, request.active()));
	}

	@DeleteMapping("/products/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Deactivate a product", description = "Soft delete: orders keep referencing the product.")
	void delete(@PathVariable long id) {
		service.setActive(id, false);
	}

	@GetMapping("/categories")
	List<CategoryResponse> categories() {
		return service.listCategories().stream().map(c -> new CategoryResponse(c.getId(), c.getName())).toList();
	}

	@PostMapping("/categories")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('ADMIN')")
	CategoryResponse createCategory(@Valid @RequestBody CategoryRequest request) {
		var c = service.createCategory(request.name());
		return new CategoryResponse(c.getId(), c.getName());
	}

}
