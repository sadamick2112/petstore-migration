package com.example.petstore.catalog;

/** A product in one locale. */
public record ProductView(
    String id, String categoryId, String name, String image, String description) {}
