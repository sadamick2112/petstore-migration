package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.test.context.ActiveProfiles;

/**
 * The MongoDB seed load and per-class reset (design-spec §14). Needs Docker: runs with {@code
 * ./mvnw verify -Pmongo}.
 */
@Tag("mongo")
@SpringBootTest
@ActiveProfiles({"test", "mongo"})
class MongoCatalogLoaderTests {

  private final MongoTemplate mongo;
  private final MongoCatalogLoader loader;

  MongoCatalogLoaderTests(MongoTemplate mongo, MongoCatalogLoader loader) {
    this.mongo = mongo;
    this.loader = loader;
  }

  private List<String> indexes(String collection) {
    return mongo.indexOps(collection).getIndexInfo().stream().map(IndexInfo::getName).toList();
  }

  @Test
  void theFlywayMigrateLoadedTheSeed() {
    assertThat(mongo.getCollection("categories").countDocuments()).isEqualTo(5);
    assertThat(mongo.getCollection("products").countDocuments()).isEqualTo(16);
    assertThat(mongo.getCollection("items").countDocuments()).isEqualTo(28);
  }

  @Test
  void createsTheDesignSpecIndexes() {
    assertThat(indexes("products"))
        .contains("categoryId", "details.en_US.name", "details.ja_JP.name", "details.zh_CN.name");
    assertThat(indexes("items")).contains("productId", "categoryId");
  }

  @Test
  void reloadRestoresChangedData() {
    mongo.getCollection("items").deleteMany(new Document());
    mongo.getCollection("categories").insertOne(new Document("_id", "EXTRA"));

    loader.reload();

    assertThat(mongo.getCollection("items").countDocuments()).isEqualTo(28);
    assertThat(mongo.getCollection("categories").countDocuments()).isEqualTo(5);
  }
}
