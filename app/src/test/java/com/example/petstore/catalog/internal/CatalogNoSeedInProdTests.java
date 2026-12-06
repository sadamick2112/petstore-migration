package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Under {@code prod} the schema exists but there is no demo data (NFR-08, design-spec §6). The
 * values below are test values, not secrets.
 */
@SpringBootTest(
    properties = {
      "PETSTORE_CARD_KEY=QUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUE=",
      "PETSTORE_DB_URL=jdbc:h2:mem:petstore-prod-seed-check"
    })
@ActiveProfiles("prod")
class CatalogNoSeedInProdTests {

  private final JdbcTemplate jdbc;

  CatalogNoSeedInProdTests(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Test
  void theCatalogTablesAreEmpty() {
    for (String table :
        new String[] {
          "category", "category_details", "product", "product_details", "item", "item_details"
        }) {
      assertThat(jdbc.queryForObject("select count(*) from " + table, Integer.class))
          .as(table)
          .isZero();
    }
  }
}
