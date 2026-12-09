package com.example.petstore.catalog.internal;

import java.util.List;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.stereotype.Component;

/**
 * Drops the catalog collections, loads the DEMO seed and creates the design-spec §14 indexes
 * (branch {@code spike/mongodb}, ADR-0024 addendum 2026-12-06). Dev and test only, like the H2
 * seed.
 */
@Component
@Profile("mongo & (dev | test)")
class MongoCatalogLoader {

  private static final Logger LOG = LoggerFactory.getLogger(MongoCatalogLoader.class);

  private final MongoTemplate mongo;

  MongoCatalogLoader(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  void reload() {
    MongoCatalogSeed seed = MongoCatalogSeed.read(new ClassPathResource(MongoCatalogSeed.LOCATION));
    replace(CatalogDocuments.CATEGORIES, seed.categories());
    replace(CatalogDocuments.PRODUCTS, seed.products());
    replace(CatalogDocuments.ITEMS, seed.items());

    IndexOperations products = mongo.indexOps(CatalogDocuments.PRODUCTS);
    index(products, "categoryId");
    for (String locale : seed.locales()) {
      index(products, CatalogDocuments.detailsPath(locale) + ".name");
    }
    IndexOperations items = mongo.indexOps(CatalogDocuments.ITEMS);
    index(items, "productId");
    index(items, "categoryId");
    LOG.info(
        "Loaded the MongoDB catalog seed: {} categories, {} products, {} items",
        seed.categories().size(),
        seed.products().size(),
        seed.items().size());
  }

  private void replace(String collection, List<Document> documents) {
    mongo.dropCollection(collection);
    mongo.insert(documents, collection);
  }

  private static void index(IndexOperations operations, String field) {
    operations.createIndex(new Index(field, Sort.Direction.ASC).named(field));
  }
}
