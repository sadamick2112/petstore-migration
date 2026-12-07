package com.example.petstore.catalog.internal;

import com.example.petstore.catalog.CategoryView;
import com.example.petstore.catalog.ProductView;
import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;
import org.bson.Document;
import org.bson.types.Decimal128;

/**
 * Mapping between the MongoDB catalog documents and the catalog views (design-spec §14, branch
 * {@code spike/mongodb}, ADR-0024 addendum 2026-12-06). Per-locale details sit under {@code
 * details.<locale>}; a missing key means "no row in this locale" (FR-11).
 */
final class CatalogDocuments {

  static final String CATEGORIES = "categories";
  static final String PRODUCTS = "products";
  static final String ITEMS = "items";

  /** Locale tags such as {@code en_US}: safe to use as one field-path segment. */
  private static final Pattern LOCALE_TAG = Pattern.compile("[A-Za-z0-9_#]+");

  private static final int ATTRIBUTES = 5;

  private CatalogDocuments() {}

  /** The field path {@code details.<locale>}; rejects anything that is not a plain locale tag. */
  static String detailsPath(String locale) {
    if (!LOCALE_TAG.matcher(locale).matches()) {
      throw new IllegalArgumentException("Not a locale tag: " + locale);
    }
    return "details." + locale;
  }

  static CategoryView category(Document category, String locale) {
    Document details = details(category, locale);
    return new CategoryView(
        category.getString("_id"),
        details.getString("name"),
        details.getString("image"),
        details.getString("descn"));
  }

  static ProductView product(Document product, String locale) {
    Document details = details(product, locale);
    return new ProductView(
        product.getString("_id"),
        product.getString("categoryId"),
        details.getString("name"),
        details.getString("image"),
        details.getString("descn"));
  }

  /** One item row; the product name comes from the {@code products} collection. */
  static ItemRow item(Document item, String productName, String locale) {
    Document details = details(item, locale);
    List<String> attrs = details.getList("attrs", String.class);
    if (attrs == null || attrs.size() != ATTRIBUTES) {
      throw new IllegalStateException(
          "Item " + item.getString("_id") + " in " + locale + " needs 5 attributes");
    }
    return new ItemRow(
        item.getString("_id"),
        item.getString("productId"),
        item.getString("categoryId"),
        productName,
        details.getString("descn"),
        details.getString("image"),
        attrs.get(0),
        attrs.get(1),
        attrs.get(2),
        attrs.get(3),
        attrs.get(4),
        decimal(details, "listPrice"),
        decimal(details, "unitCost"));
  }

  /** The name of a product document in the locale. */
  static String productName(Document product, String locale) {
    return details(product, locale).getString("name");
  }

  /**
   * The regex for SQL {@code LIKE %keyword%} as the relational search runs it on H2: {@code %} is
   * any run of characters, {@code _} one character, and {@code \} (H2's default escape) makes the
   * next character literal. Everything else is quoted. Use it unanchored, case-insensitive and
   * dot-all.
   */
  static String likeToRegex(String keyword) {
    StringBuilder regex = new StringBuilder();
    StringBuilder literal = new StringBuilder();
    for (int i = 0; i < keyword.length(); i++) {
      char c = keyword.charAt(i);
      if (c == '\\') {
        literal.append(i + 1 < keyword.length() ? keyword.charAt(++i) : c);
      } else if (c == '%' || c == '_') {
        flush(regex, literal);
        regex.append(c == '%' ? ".*" : ".");
      } else {
        literal.append(c);
      }
    }
    flush(regex, literal);
    return regex.toString();
  }

  private static void flush(StringBuilder regex, StringBuilder literal) {
    if (!literal.isEmpty()) {
      regex.append(Pattern.quote(literal.toString()));
      literal.setLength(0);
    }
  }

  private static Document details(Document document, String locale) {
    Document all = document.get("details", Document.class);
    Document details = all == null ? null : all.get(locale, Document.class);
    if (details == null) {
      throw new IllegalStateException(
          "No details in " + locale + " for " + document.getString("_id"));
    }
    return details;
  }

  /** {@code Decimal128} to {@code BigDecimal}, keeping the stored scale (design-spec §14). */
  private static BigDecimal decimal(Document details, String field) {
    return details.get(field, Decimal128.class).bigDecimalValue();
  }
}
