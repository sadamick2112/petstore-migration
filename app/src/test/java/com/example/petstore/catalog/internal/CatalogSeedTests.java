package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * The Flyway seed of the {@code test} profile (NFR-08, design-spec §6): 5 categories, 16 products,
 * 28 items and 15 + 48 + 83 detail rows, ported from the legacy {@code Populate-UTF8.xml}.
 */
@SpringBootTest
@ActiveProfiles("test")
class CatalogSeedTests {

  private final JdbcTemplate jdbc;

  CatalogSeedTests(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  private int count(String table) {
    return jdbc.queryForObject("select count(*) from " + table, Integer.class);
  }

  @Test
  void loadsTheSeedRowCounts() {
    assertThat(count("category")).isEqualTo(5);
    assertThat(count("product")).isEqualTo(16);
    assertThat(count("item")).isEqualTo(28);
    assertThat(count("category_details")).isEqualTo(15);
    assertThat(count("product_details")).isEqualTo(48);
    assertThat(count("item_details")).isEqualTo(83);
  }

  @Test
  void hasThreeLocalesForEveryCategoryAndProductButOneItemRowIsMissing() {
    assertThat(count("item_details where locale = 'en_US'")).isEqualTo(28);
    assertThat(count("item_details where locale = 'ja_JP'")).isEqualTo(27);
    assertThat(count("item_details where locale = 'zh_CN'")).isEqualTo(28);
    assertThat(count("item_details where itemid = 'EST-15' and locale = 'ja_JP'")).isZero();
  }

  @Test
  void storesTheLegacyPricesPerLocale() {
    assertThat(
            jdbc.queryForObject(
                "select listprice from item_details where itemid = 'EST-1' and locale = 'en_US'",
                java.math.BigDecimal.class))
        .isEqualByComparingTo("16.50");
    assertThat(
            jdbc.queryForObject(
                "select listprice from item_details where itemid = 'EST-1' and locale = 'ja_JP'",
                java.math.BigDecimal.class))
        .isEqualByComparingTo("1951");
  }
}
