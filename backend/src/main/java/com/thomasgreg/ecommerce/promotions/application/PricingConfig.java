package com.thomasgreg.ecommerce.promotions.application;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.thomasgreg.ecommerce.promotions.domain.pricing.DiscountEngine;
import com.thomasgreg.ecommerce.promotions.domain.pricing.FrequentCustomerRule;
import com.thomasgreg.ecommerce.promotions.domain.pricing.HighestBasePlusAdditivePolicy;
import com.thomasgreg.ecommerce.promotions.domain.pricing.RandomOrderRule;
import com.thomasgreg.ecommerce.promotions.domain.pricing.RangeBaseRule;
import com.thomasgreg.ecommerce.promotions.domain.pricing.StackingPolicy;

/** The engine has no Spring annotations; this is where it is wired. Swap the policy bean to change how discounts combine. */
@Configuration(proxyBeanMethods = false)
class PricingConfig {

	@Bean
	StackingPolicy stackingPolicy() {
		return new HighestBasePlusAdditivePolicy();
	}

	@Bean
	DiscountEngine discountEngine(StackingPolicy policy) {
		return new DiscountEngine(List.of(new RangeBaseRule(), new RandomOrderRule(), new FrequentCustomerRule()), policy);
	}

}
