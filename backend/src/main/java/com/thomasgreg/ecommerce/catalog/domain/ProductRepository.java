package com.thomasgreg.ecommerce.catalog.domain;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

	boolean existsBySku(String sku);

	List<Product> findByIdInOrderById(Collection<Long> ids);

}
