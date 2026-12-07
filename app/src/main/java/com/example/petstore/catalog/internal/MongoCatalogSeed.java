package com.example.petstore.catalog.internal;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.bson.Document;
import org.springframework.core.io.Resource;

/**
 * The MongoDB catalog seed: DEMO DATA generated from {@code V10_1} by {@code
 * scripts/make_mongo_seed.py} (ADR-0024 addendum 2026-12-06, design-spec §14). Extended JSON keeps
 * the prices as {@code Decimal128} with their scale.
 */
record MongoCatalogSeed(List<Document> categories, List<Document> products, List<Document> items) {

  static final String LOCATION = "db/mongo/catalog-seed.json";

  static MongoCatalogSeed read(Resource resource) {
    Document root;
    try {
      root = Document.parse(resource.getContentAsString(StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new IllegalStateException("Cannot read the MongoDB catalog seed " + resource, e);
    }
    return new MongoCatalogSeed(
        collection(root, CatalogDocuments.CATEGORIES),
        collection(root, CatalogDocuments.PRODUCTS),
        collection(root, CatalogDocuments.ITEMS));
  }

  private static List<Document> collection(Document root, String name) {
    List<Document> documents = root.getList(name, Document.class);
    if (documents == null) {
      throw new IllegalStateException("The MongoDB catalog seed has no " + name);
    }
    return List.copyOf(documents);
  }

  /** The locales with product details, sorted: one name index each (design-spec §14). */
  Set<String> locales() {
    Set<String> locales = new TreeSet<>();
    products.forEach(p -> locales.addAll(p.get("details", Document.class).keySet()));
    return locales;
  }
}
