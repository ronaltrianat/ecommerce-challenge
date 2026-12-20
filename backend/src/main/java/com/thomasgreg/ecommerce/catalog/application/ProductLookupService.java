package com.thomasgreg.ecommerce.catalog.application;

import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.thomasgreg.ecommerce.catalog.api.ProductLookup;
import com.thomasgreg.ecommerce.catalog.api.ProductView;
import com.thomasgreg.ecommerce.catalog.domain.ProductRepository;

@Service
class ProductLookupService implements ProductLookup {

	private final ProductRepository products;

	ProductLookupService(ProductRepository products) {
		this.products = products;
	}

	@Override
	@Transactional(readOnly = true)
	public List<ProductView> findByIds(Collection<Long> ids) {
		return products.findByIdInOrderById(ids).stream()
			.map(p -> new ProductView(p.getId(), p.getSku(), p.getName(), p.getPrice(), p.isActive()))
			.toList();
	}

}
