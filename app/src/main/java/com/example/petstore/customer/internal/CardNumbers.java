package com.example.petstore.customer.internal;

import java.util.regex.Pattern;

/** Card number display and format rules (FR-44, FR-47, ADR-0013, ADR-0016). */
final class CardNumbers {

  private static final Pattern FORMAT = Pattern.compile("[0-9 -]*");

  private CardNumbers() {}

  /** {@code ****} + the last four digits, or an empty string when there is no number. */
  static String mask(String number) {
    String digits = digitsOf(number);
    if (digits.isEmpty()) {
      return "";
    }
    return "****" + digits.substring(Math.max(0, digits.length() - 4));
  }

  /** Digits, spaces or dashes only, with 12 to 19 digits (ADR-0016, design-spec §8). */
  static boolean isValidFormat(String number) {
    if (number == null || !FORMAT.matcher(number).matches()) {
      return false;
    }
    int digits = digitsOf(number).length();
    return digits >= 12 && digits <= 19;
  }

  private static String digitsOf(String number) {
    return number == null ? "" : number.replaceAll("[^0-9]", "");
  }
}
