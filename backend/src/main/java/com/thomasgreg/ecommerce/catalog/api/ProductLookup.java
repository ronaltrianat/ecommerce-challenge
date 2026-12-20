package com.thomasgreg.ecommerce.catalog.api;

import java.util.Collection;
import java.util.List;

/** Public contract of the catalog module for other modules. */
public interface ProductLookup {

	/** Products found for the given ids (missing ids are simply absent), ordered by id. */
	List<ProductView> findByIds(Collection<Long> ids);

}
