package com.thomasgreg.ecommerce.orders.application;

/** A requested product and quantity. */
public record OrderLine(long productId, int quantity) {
}
