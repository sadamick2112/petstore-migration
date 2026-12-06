package com.example.petstore.order;

/**
 * What the user is told about a placed order (FR-59).
 *
 * @param orderId {@code "1001"} + the sequence value
 * @param email the billing e-mail address, possibly empty
 */
public record PlacedOrder(String orderId, String email) {}
