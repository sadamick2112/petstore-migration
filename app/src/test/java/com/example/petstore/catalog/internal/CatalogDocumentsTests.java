package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.catalog.CategoryView;
import com.example.petstore.catalog.ProductView;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Document mapping and the LIKE-to-regex rule of the MongoDB catalog (design-spec §14). */
class CatalogDocumentsTests {

  private static Document details(String locale, Document body) {
    return new Document(locale, body);
  }

  @Test
  void mapsACategoryInTheLocale() {
    Document category =
        new Document("_id", "FISH")
            .append(
                "details",
                details(
                    "ja_JP",
                    new Document("name", "魚").append("image", "fish.gif").append("descn", null)));

    assertThat(CatalogDocuments.category(category, "ja_JP"))
        .isEqualTo(new CategoryView("FISH", "魚", "fish.gif", null));
  }

  @Test
  void mapsAProductWithItsCategory() {
    Document product =
        new Document("_id", "FI-SW-01")
            .append("categoryId", "FISH")
            .append(
                "details",
                details(
                    "en_US",
                    new Document("name", "Angelfish")
                        .append("image", "fish1.jpg")
                        .append("descn", "Salt Water fish")));

    assertThat(CatalogDocuments.product(product, "en_US"))
        .isEqualTo(
            new ProductView("FI-SW-01", "FISH", "Angelfish", "fish1.jpg", "Salt Water fish"));
  }

  @Test
  void mapsAnItemWithTheProductNameAndKeepsThePriceScale() {
    Document item =
        new Document("_id", "EST-1")
            .append("productId", "FI-SW-01")
            .append("categoryId", "FISH")
            .append(
                "details",
                details(
                    "en_US",
                    new Document("listPrice", Decimal128.parse("16.50"))
                        .append("unitCost", Decimal128.parse("10.00"))
                        .append("image", "fish3.gif")
                        .append("descn", "Fresh Water fish")
                        .append("attrs", Arrays.asList("Large", "Cuddly", null, null, null))));

    ItemRow row = CatalogDocuments.item(item, "Koi", "en_US");

    assertThat(row)
        .isEqualTo(
            new ItemRow(
                "EST-1",
                "FI-SW-01",
                "FISH",
                "Koi",
                "Fresh Water fish",
                "fish3.gif",
                "Large",
                "Cuddly",
                null,
                null,
                null,
                new BigDecimal("16.50"),
                new BigDecimal("10.00")));
    assertThat(row.listPrice().scale()).isEqualTo(2);
  }

  @Test
  void anItemWithoutFiveAttributesIsCorruptData() {
    Document item =
        new Document("_id", "EST-1")
            .append("productId", "P")
            .append("categoryId", "C")
            .append(
                "details",
                details(
                    "en_US",
                    new Document("listPrice", Decimal128.parse("1"))
                        .append("unitCost", Decimal128.parse("1"))
                        .append("attrs", List.of("a"))));

    assertThatThrownBy(() -> CatalogDocuments.item(item, "n", "en_US"))
        .isInstanceOf(IllegalStateException.class);
  }

  @ParameterizedTest(name = "[{index}] LIKE %{0}% -> {1}")
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '"',
      value = {
        "fish        | \\Qfish\\E",
        "f%sh        | \\Qf\\E.*\\Qsh\\E",
        "f_sh        | \\Qf\\E.\\Qsh\\E",
        "a.b*c       | \\Qa.b*c\\E",
      })
  void translatesALikeKeywordToAContainsRegex(String keyword, String regex) {
    assertThat(CatalogDocuments.likeToRegex(keyword)).isEqualTo(regex);
  }

  @ParameterizedTest(name = "[{index}] {0} in \"{1}\" -> {2}")
  @CsvSource(
      delimiter = '|',
      value = {
        "fish     | Salt Water Fish   | true",
        "f%h      | Salt Water Fish   | true",
        "w_ter    | Salt Water Fish   | true",
        "w_ter    | Salt Wter Fish    | false",
        "a.t      | Salt Water Fish   | false",
        "a.t      | a.t               | true",
        "\\%      | a\\b               | true",
        "\\%      | 100% fish         | false",
        "a\\_b    | a\\xb              | true",
        "a\\_b    | a_b               | false",
        "\\e      | x\\ey              | true",
        "\\e      | xey               | false",
        "x\\E(    | ax\\E(b           | true",
        "x\\E(    | axE(b             | false",
        "犬        | 大きな犬          | true",
      })
  void theRegexMatchesLikeTheCaseInsensitiveLike(String keyword, String text, boolean matches) {
    Pattern pattern =
        Pattern.compile(
            CatalogDocuments.likeToRegex(keyword), Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    assertThat(pattern.matcher(text).find()).isEqualTo(matches);
  }

  /**
   * Hibernate sends {@code like ? escape ''}: H2 then has no escape character, so a backslash is an
   * ordinary character (checked on H2 2.3.232; ADR-0024 result addendum, finding 8).
   */
  @Test
  void aBackslashIsAnOrdinaryCharacterEvenAtTheEnd() {
    Pattern pattern = Pattern.compile(CatalogDocuments.likeToRegex("a\\"));
    assertThat(pattern.matcher("xa\\y").find()).isTrue();
    assertThat(pattern.matcher("xay").find()).isFalse();
  }

  @Test
  void onlyPlainLocaleTagsBecomeFieldPaths() {
    assertThat(CatalogDocuments.detailsPath("zh_CN")).isEqualTo("details.zh_CN");
    assertThatThrownBy(() -> CatalogDocuments.detailsPath("en.US"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> CatalogDocuments.detailsPath("$where"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
