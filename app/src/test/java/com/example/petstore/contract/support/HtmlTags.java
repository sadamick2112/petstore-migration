package com.example.petstore.contract.support;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal reading of start tags and attributes in rendered HTML, with the JDK only (design-spec §12
 * allows no HTML parser). Enough for the attributes the contract tests read; not a general parser.
 */
final class HtmlTags {

  private static final Pattern START_TAG = Pattern.compile("<[A-Za-z][^<>]*>");
  private static final Pattern ATTRIBUTE =
      Pattern.compile(
          "(?<![\\w-])([A-Za-z_:][\\w.:-]*)(?:\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'=<>`]+)))?");
  private static final Pattern CHARACTER_REFERENCE =
      Pattern.compile("&(?:#(\\d+)|#[xX]([0-9A-Fa-f]+)|(amp|lt|gt|quot|apos));");

  private HtmlTags() {}

  /** Start tags in document order, each as its attribute names (lower case) and decoded values. */
  static List<Tag> startTags(String html) {
    List<Tag> tags = new ArrayList<>();
    Matcher tag = START_TAG.matcher(html);
    while (tag.find()) {
      String text = tag.group();
      int nameEnd = 1;
      while (nameEnd < text.length() && !isEndOfName(text.charAt(nameEnd))) {
        nameEnd++;
      }
      Tag parsed = new Tag(text.substring(1, nameEnd).toLowerCase(Locale.ROOT), new ArrayList<>());
      Matcher attribute = ATTRIBUTE.matcher(text.substring(nameEnd, text.length() - 1));
      while (attribute.find()) {
        String value = firstNonNull(attribute.group(2), attribute.group(3), attribute.group(4));
        parsed.attributes().add(new Attribute(attribute.group(1).toLowerCase(Locale.ROOT), value));
      }
      tags.add(parsed);
    }
    return tags;
  }

  private static boolean isEndOfName(char c) {
    return Character.isWhitespace(c) || c == '/' || c == '>';
  }

  private static String firstNonNull(String... values) {
    for (String value : values) {
      if (value != null) {
        return decode(value);
      }
    }
    return "";
  }

  /** Decodes numeric and the basic named character references. */
  static String decode(String value) {
    return CHARACTER_REFERENCE
        .matcher(value)
        .replaceAll(m -> {
          String decoded;
          if (m.group(1) != null) {
            decoded = Character.toString(Integer.parseInt(m.group(1)));
          } else if (m.group(2) != null) {
            decoded = Character.toString(Integer.parseInt(m.group(2), 16));
          } else {
            decoded =
                switch (m.group(3)) {
                  case "amp" -> "&";
                  case "lt" -> "<";
                  case "gt" -> ">";
                  case "quot" -> "\"";
                  default -> "'";
                };
          }
          return Matcher.quoteReplacement(decoded);
        });
  }

  record Attribute(String name, String value) {}

  record Tag(String name, List<Attribute> attributes) {

    Optional<String> attribute(String attributeName) {
      return attributes.stream()
          .filter(a -> a.name().equals(attributeName))
          .map(Attribute::value)
          .findFirst();
    }

    boolean has(String attributeName) {
      return attribute(attributeName).isPresent();
    }
  }
}
