package com.example.petstore.cart.internal;

/** The quantity rules shared by the HTML form and the API (ADR-0020, design-spec §8). */
final class Quantity {

  static final int MAX = 999;

  private Quantity() {}

  /**
   * Parses a quantity as legacy {@code CartHTMLAction} did: anything that is not an {@code int}
   * (text, a decimal, an overflow, null) is 0, which removes the line.
   */
  static int parse(String text) {
    if (text == null) {
      return 0;
    }
    try {
      return Integer.parseInt(text);
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  static boolean isTooLarge(int quantity) {
    return quantity > MAX;
  }
}
