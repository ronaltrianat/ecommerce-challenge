package com.thomasgreg.ecommerce.inventory.api;

/** An active product that currently has stock. */
public record AvailableProduct(long productId, int available) {
}
