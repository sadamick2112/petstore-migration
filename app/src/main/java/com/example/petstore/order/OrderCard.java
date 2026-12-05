package com.example.petstore.order;

/** The order's card: masked number, type and expiry (ADR-0008). */
public record OrderCard(String maskedNumber, String type, String expiry) {}
