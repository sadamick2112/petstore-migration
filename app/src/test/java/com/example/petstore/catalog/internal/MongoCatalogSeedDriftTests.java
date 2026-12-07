package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Drift guard for the generated MongoDB seed (ADR-0024 addendum 2026-12-06): the JSON holds the
 * same catalog as the H2 tables that Flyway loads from {@code V10_1}. Runs in the default build.
 */
@SpringBootTest
@ActiveProfiles("test")
class MongoCatalogSeedDriftTests {

  private final JdbcTemplate jdbc;
  private final MongoCatalogSeed seed =
      MongoCatalogSeed.read(new ClassPathResource(MongoCatalogSeed.LOCATION));

  MongoCatalogSeedDriftTests(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  private static Map<String, Document> byId(List<Document> documents) {
    Map<String, Document> map = new LinkedHashMap<>();
    documents.forEach(d -> map.put(d.getString("_id"), d));
    return map;
  }

  private Map<String, Document> fromTables(String parent, String details, String sql) {
    Map<String, Document> map = new LinkedHashMap<>();
    jdbc.query(
        "select * from " + parent,
        rs -> {
          Document document = new Document("_id", rs.getString(1));
          if (rs.getMetaData().getColumnCount() > 1) {
            String key = parent.equals("product") ? "categoryId" : "productId";
            document.append(key, rs.getString(2));
          }
          map.put(rs.getString(1), document.append("details", new Document()));
        });
    jdbc.query(
        sql,
        rs -> {
          Document body = new Document();
          if (details.equals("item_details")) {
            body.append("listPrice", new Decimal128(rs.getBigDecimal("listprice")))
                .append("unitCost", new Decimal128(rs.getBigDecimal("unitcost")))
                .append("image", rs.getString("image"))
                .append("descn", rs.getString("descn"));
            List<String> attrs = new ArrayList<>();
            for (int n = 1; n <= 5; n++) {
              attrs.add(rs.getString("attr" + n));
            }
            body.append("attrs", attrs);
          } else {
            body.append("name", rs.getString("name"))
                .append("image", rs.getString("image"))
                .append("descn", rs.getString("descn"));
          }
          map.get(rs.getString(1)).get("details", Document.class).append(rs.getString(2), body);
        });
    return map;
  }

  @Test
  void categoriesMatchTheH2Seed() {
    assertThat(byId(seed.categories()))
        .isEqualTo(
            fromTables(
                "category",
                "category_details",
                "select catid, locale, name, image, descn from category_details"));
  }

  @Test
  void productsMatchTheH2Seed() {
    assertThat(byId(seed.products()))
        .isEqualTo(
            fromTables(
                "product",
                "product_details",
                "select productid, locale, name, image, descn from product_details"));
  }

  @Test
  void itemsMatchTheH2SeedIncludingTheirCategory() {
    Map<String, Document> expected =
        fromTables(
            "item",
            "item_details",
            "select itemid, locale, listprice, unitcost, image, descn,"
                + " attr1, attr2, attr3, attr4, attr5 from item_details");
    jdbc.query(
        "select i.itemid, p.catid from item i join product p on p.productid = i.productid",
        rs -> {
          Document item = expected.get(rs.getString(1));
          Object details = item.remove("details");
          item.append("categoryId", rs.getString(2)).append("details", details);
        });

    assertThat(byId(seed.items())).isEqualTo(expected);
  }

  @Test
  void pricesKeepTheColumnScale() {
    BigDecimal listPrice =
        seed.items()
            .getFirst()
            .get("details", Document.class)
            .get("ja_JP", Document.class)
            .get("listPrice", Decimal128.class)
            .bigDecimalValue();
    assertThat(listPrice).isEqualTo(new BigDecimal("1951.00"));
    assertThat(Arrays.asList(listPrice.scale())).containsExactly(2);
  }
}
