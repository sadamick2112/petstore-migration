package com.example.petstore.catalog.internal;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Search keyword parsing (ADR-0019, FR-06 to FR-08). The query is split on whitespace like legacy
 * {@code StringTokenizer}, lower-cased with {@code Locale.ROOT}, de-duplicated (legacy used a
 * {@code HashSet}) and limited to the first ten keywords. {@code %} and {@code _} stay as typed and
 * act as wildcards.
 */
final class Keywords {

  static final int MAX = 10;

  private Keywords() {}

  static List<String> parse(String query) {
    if (query == null) {
      return List.of();
    }
    Set<String> distinct = new LinkedHashSet<>();
    for (String token : query.split("\\s+")) {
      if (!token.isEmpty()) {
        distinct.add(token.toLowerCase(Locale.ROOT));
      }
    }
    List<String> all = new ArrayList<>(distinct);
    return List.copyOf(all.subList(0, Math.min(all.size(), MAX)));
  }
}
