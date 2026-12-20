package com.thomasgreg.ecommerce.catalog.web;

import java.math.BigDecimal;
import java.time.Instant;

import com.thomasgreg.ecommerce.catalog.application.ProductService.ProductDetails;
import com.thomasgreg.ecommerce.catalog.application.ProductService.ProductData;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

final class ProductDtos {

	private ProductDtos() {
	}

	record CreateProductRequest(
			@NotBlank @Size(max = 40) @Pattern(regexp = "[A-Za-z0-9._-]+", message = "only letters, digits, '.', '_' and '-'") String sku,
			@NotBlank @Size(max = 160) String name,
			@Size(max = 2000) String description,
			Long categoryId,
			@NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
			Boolean active,
			@Min(0) Integer initialStock) {

		ProductData toData() {
			return new ProductData(sku, name, description, categoryId, price);
		}
	}

	/** The SKU is immutable; {@code version} is the value read earlier (optimistic locking). */
	record UpdateProductRequest(
			@NotBlank @Size(max = 160) String name,
			@Size(max = 2000) String description,
			Long categoryId,
			@NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
			@NotNull Long version) {
	}

	record ActiveRequest(@NotNull Boolean active) {
	}

	record CategoryRequest(@NotBlank @Size(max = 80) String name) {
	}

	record CategoryResponse(Long id, String name) {
	}

	record ProductResponse(Long id, String sku, String name, String description, Long categoryId, String categoryName,
			BigDecimal price, boolean active, Long version, Instant createdAt, Instant updatedAt) {

		static ProductResponse from(ProductDetails d) {
			var p = d.product();
			return new ProductResponse(p.getId(), p.getSku(), p.getName(), p.getDescription(), p.getCategoryId(),
					d.categoryName(), p.getPrice(), p.isActive(), p.getVersion(), p.getCreatedAt(), p.getUpdatedAt());
		}
	}

}
