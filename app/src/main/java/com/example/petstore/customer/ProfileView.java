package com.example.petstore.customer;

/** The profile of a customer (FR-42): language, favourite category and the two preferences. */
public record ProfileView(
    String preferredLanguage, String favoriteCategory, boolean myList, boolean banner) {}
