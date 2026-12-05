package com.example.petstore.catalog;

import java.util.List;

/** One page of results: {@code start} is the offset, {@code hasNext} is from a count+1 query. */
public record Page<T>(List<T> items, int start, boolean hasNext) {}
