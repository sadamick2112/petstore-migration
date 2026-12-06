package com.example.petstore.customer.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The option lists of the account forms (design-spec §8, ADR-0016 addendum). A stored value that is
 * not in a list is added as an extra, selected option, so editing never changes it silently.
 */
final class Options {

  static final List<String> CARD_TYPES = List.of("Java(TM) Card", "Duke Express", "Meow Card");
  static final List<String> MONTHS =
      List.of("01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12");
  static final List<String> YEARS = List.of("2001", "2002", "2003", "2004", "2005");
  static final List<String> LANGUAGES = List.of("en_US", "ja_JP", "zh_CN");
  static final List<String> CATEGORIES = List.of("BIRDS", "CATS", "DOGS", "FISH", "REPTILES");
  static final List<String> STATES = List.of("California", "New York", "Texas");
  static final List<String> COUNTRIES = List.of("USA", "Canada", "Japan", "China");

  private static final Map<String, String> STATE_KEYS =
      Map.of("California", "california", "New York", "new_york", "Texas", "texas");
  private static final Map<String, String> COUNTRY_KEYS =
      Map.of("USA", "usa", "Canada", "canada", "Japan", "japan", "China", "china");
  private static final Map<String, String> LANGUAGE_KEYS =
      Map.of("en_US", "english", "ja_JP", "japanese", "zh_CN", "chinese");
  private static final Map<String, String> CATEGORY_KEYS =
      Map.of(
          "BIRDS", "birds", "CATS", "cats", "DOGS", "dogs", "FISH", "fish", "REPTILES", "reptiles");

  /**
   * One {@code <option>}.
   *
   * @param value the submitted value
   * @param labelKey the message key of the label, or null when the label is the value itself
   * @param selected whether it is the current value
   */
  record Option(String value, String labelKey, boolean selected) {}

  private Options() {}

  static List<Option> cardTypes(String current) {
    return plain(CARD_TYPES, current);
  }

  static List<Option> months(String current) {
    return plain(MONTHS, current);
  }

  static List<Option> years(String current) {
    return plain(YEARS, current);
  }

  /** States with the screen's label keys ({@code create_customer}, {@code update_customer}). */
  static List<Option> states(String screen, String current) {
    return keyed(STATES, STATE_KEYS, screen + ".state.", current);
  }

  static List<Option> countries(String screen, String current) {
    return keyed(COUNTRIES, COUNTRY_KEYS, screen + ".country.", current);
  }

  static List<Option> languages(String screen, String current) {
    return keyed(LANGUAGES, LANGUAGE_KEYS, screen + ".language.", current);
  }

  static List<Option> categories(String screen, String current) {
    return keyed(CATEGORIES, CATEGORY_KEYS, screen + ".category.", current);
  }

  private static List<Option> plain(List<String> values, String current) {
    Map<String, String> noKeys = new LinkedHashMap<>();
    return keyed(values, noKeys, null, current);
  }

  private static List<Option> keyed(
      List<String> values, Map<String, String> keys, String prefix, String current) {
    List<Option> options = new ArrayList<>();
    for (String value : values) {
      String key = prefix == null || !keys.containsKey(value) ? null : prefix + keys.get(value);
      options.add(new Option(value, key, value.equals(current)));
    }
    if (current != null && !current.isBlank() && !values.contains(current)) {
      options.add(new Option(current, null, true));
    }
    return options;
  }
}
