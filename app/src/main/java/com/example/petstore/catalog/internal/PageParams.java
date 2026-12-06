package com.example.petstore.catalog.internal;

/**
 * The {@code start} and {@code count} request parameters after the fallback and cap of ADR-0019
 * (FR-09). Legacy passed them through unchecked ({@code CatalogHelper.java:97-147}).
 */
record PageParams(int start, int count) {

  static final int DEFAULT_COUNT = 2;
  static final int MAX_COUNT = 50;

  /**
   * Parses the raw parameters. A missing, non-numeric or negative {@code start} gives 0. A missing,
   * non-numeric or non-positive {@code count} gives 2, and a count above 50 gives 50.
   */
  static PageParams of(String start, String count) {
    int parsedStart = parse(start, -1);
    int parsedCount = parse(count, -1);
    return new PageParams(
        parsedStart < 0 ? 0 : parsedStart,
        parsedCount < 1 ? DEFAULT_COUNT : Math.min(parsedCount, MAX_COUNT));
  }

  private static int parse(String value, int invalid) {
    if (value == null) {
      return invalid;
    }
    try {
      return Integer.parseInt(value.strip());
    } catch (NumberFormatException e) {
      return invalid;
    }
  }
}
