package com.thomasgreg.ecommerce.catalog.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.thomasgreg.ecommerce.catalog.api.ProductCreated;
import com.thomasgreg.ecommerce.catalog.domain.Category;
import com.thomasgreg.ecommerce.catalog.domain.CategoryRepository;
import com.thomasgreg.ecommerce.catalog.domain.Product;
import com.thomasgreg.ecommerce.catalog.domain.ProductRepository;
import com.thomasgreg.ecommerce.catalog.domain.ProductSearchCriteria;
import com.thomasgreg.ecommerce.catalog.domain.ProductSpecifications;
import com.thomasgreg.ecommerce.shared.AuditEvent;
import com.thomasgreg.ecommerce.shared.BusinessRuleException;
import com.thomasgreg.ecommerce.shared.ConflictException;
import com.thomasgreg.ecommerce.shared.NotFoundException;

@Service
public class ProductService {

	/** A product together with its category name, ready to be shown. */
	public record ProductDetails(Product product, String categoryName) {
	}

	public record ProductData(String sku, String name, String description, Long categoryId, BigDecimal price) {
	}

	private final ProductRepository products;
	private final CategoryRepository categories;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	ProductService(ProductRepository products, CategoryRepository categories, ApplicationEventPublisher events, Clock clock) {
		this.products = products;
		this.categories = categories;
		this.events = events;
		this.clock = clock;
	}

	@Transactional
	public ProductDetails create(ProductData data, boolean active, int initialStock) {
		String sku = data.sku().trim().toUpperCase(java.util.Locale.ROOT);
		if (products.existsBySku(sku)) {
			throw skuTaken();
		}
		requireCategory(data.categoryId());
		Product product;
		try {
			product = products.saveAndFlush(Product.create(sku, data.name(), data.description(), data.categoryId(),
					data.price(), active, clock.instant()));
		}
		catch (DataIntegrityViolationException race) {
			throw skuTaken();
		}
		events.publishEvent(new ProductCreated(product.getId(), initialStock));
		events.publishEvent(AuditEvent.of("PRODUCT_CREATED", "Product", product.getId(), product.snapshot()));
		return details(product);
	}

	@Transactional
	public ProductDetails update(long id, ProductData data, long expectedVersion) {
		Product product = load(id);
		checkVersion(product, expectedVersion);
		requireCategory(data.categoryId());
		Map<String, Object> before = product.snapshot();
		product.update(data.name(), data.description(), data.categoryId(), data.price(), clock.instant());
		events.publishEvent(AuditEvent.of("PRODUCT_UPDATED", "Product", id, beforeAfter(before, product.snapshot())));
		return details(product);
	}

	/** Soft state change: orders keep referencing the product, so it is never physically deleted. */
	@Transactional
	public ProductDetails setActive(long id, boolean active) {
		Product product = load(id);
		if (product.isActive() != active) {
			Map<String, Object> before = product.snapshot();
			product.setActive(active, clock.instant());
			events.publishEvent(AuditEvent.of(active ? "PRODUCT_ACTIVATED" : "PRODUCT_DEACTIVATED", "Product", id,
					beforeAfter(before, product.snapshot())));
		}
		return details(product);
	}

	/** Customers only ever see active products; an inactive one looks like it does not exist. */
	@Transactional(readOnly = true)
	public ProductDetails get(long id, boolean admin) {
		Product product = load(id);
		if (!admin && !product.isActive()) {
			throw notFound();
		}
		return details(product);
	}

	@Transactional(readOnly = true)
	public Page<ProductDetails> search(ProductSearchCriteria criteria, Pageable pageable, boolean admin) {
		ProductSearchCriteria effective = admin ? criteria : new ProductSearchCriteria(criteria.text(),
				criteria.categoryId(), criteria.minPrice(), criteria.maxPrice(), true, criteria.createdFrom(),
				criteria.createdTo());
		Page<Product> page = products.findAll(ProductSpecifications.matching(effective), pageable);
		Map<Long, String> names = categoryNames(page.getContent().stream().map(Product::getCategoryId)
			.filter(java.util.Objects::nonNull).collect(Collectors.toSet()));
		return page.map(p -> new ProductDetails(p, p.getCategoryId() == null ? null : names.get(p.getCategoryId())));
	}

	@Transactional(readOnly = true)
	public List<Category> listCategories() {
		return categories.findAll(org.springframework.data.domain.Sort.by("name"));
	}

	@Transactional
	public Category createCategory(String name) {
		String trimmed = name.trim();
		if (categories.existsByName(trimmed)) {
			throw new ConflictException("category_exists", "A category with this name already exists.");
		}
		Category category = categories.save(new Category(trimmed));
		events.publishEvent(AuditEvent.of("CATEGORY_CREATED", "Category", category.getId(), Map.of("name", trimmed)));
		return category;
	}

	private Product load(long id) {
		return products.findById(id).orElseThrow(ProductService::notFound);
	}

	private void requireCategory(Long categoryId) {
		if (categoryId != null && !categories.existsById(categoryId)) {
			throw new BusinessRuleException("category_not_found", "The category does not exist.");
		}
	}

	private static void checkVersion(Product product, long expected) {
		if (!Long.valueOf(expected).equals(product.getVersion())) {
			throw new ConflictException("concurrent_modification",
					"The product was modified by someone else. Reload it and try again.");
		}
	}

	private ProductDetails details(Product product) {
		return new ProductDetails(product, product.getCategoryId() == null ? null
				: categoryNames(Set.of(product.getCategoryId())).get(product.getCategoryId()));
	}

	private Map<Long, String> categoryNames(Set<Long> ids) {
		Map<Long, String> names = new HashMap<>();
		if (!ids.isEmpty()) {
			categories.findAllById(ids).forEach(c -> names.put(c.getId(), c.getName()));
		}
		return names;
	}

	private static Map<String, Object> beforeAfter(Map<String, Object> before, Map<String, Object> after) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("before", before);
		m.put("after", after);
		return m;
	}

	private static NotFoundException notFound() {
		return new NotFoundException("product_not_found", "Product not found.");
	}

	private static ConflictException skuTaken() {
		return new ConflictException("sku_taken", "A product with this SKU already exists.");
	}

}
