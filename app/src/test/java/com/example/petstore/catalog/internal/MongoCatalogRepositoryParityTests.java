package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

/**
 * Every {@link CatalogRepository} method answers the same on MongoDB as on H2 for the whole seed
 * (ADR-0024 addendum 2026-12-06): both repositories run side by side in one {@code mongo} context.
 * Needs Docker: runs with {@code ./mvnw verify -Pmongo}.
 */
@Tag("mongo")
@SpringBootTest
@ActiveProfiles({"test", "mongo"})
class MongoCatalogRepositoryParityTests {

  private static final List<String> LOCALES = List.of("en_US", "ja_JP", "zh_CN", "fr_FR");
  private static final List<OffsetLimit> WINDOWS =
      List.of(new OffsetLimit(0, 100), new OffsetLimit(0, 2), new OffsetLimit(1, 3));

  private final CatalogRepository jpa;
  private final CatalogRepository mongo;

  MongoCatalogRepositoryParityTests(ApplicationContext context) {
    this.jpa = context.getBean("catalogRepository", CatalogRepository.class);
    this.mongo = context.getBean(CatalogRepository.class);
  }

  /** Every seeded category ID, plus one that does not exist. */
  private List<String> categoryIds() {
    List<String> ids = new ArrayList<>();
    jpa.categories("en_US", new OffsetLimit(0, 100)).forEach(c -> ids.add(c.id()));
    ids.add("NONE");
    return ids;
  }

  @Test
  void theMongoRepositoryIsThePrimaryOne() {
    assertThat(mongo).isInstanceOf(MongoCatalogRepository.class);
    assertThat(jpa).isNotInstanceOf(MongoCatalogRepository.class);
  }

  @Test
  void categoriesAndExistence() {
    for (String locale : LOCALES) {
      for (OffsetLimit window : WINDOWS) {
        assertThat(mongo.categories(locale, window))
            .as("%s %s", locale, window.getOffset())
            .isEqualTo(jpa.categories(locale, window));
      }
      for (String id : List.of("FISH", "BIRDS", "NONE", "fish")) {
        assertThat(mongo.categoryExists(id, locale))
            .as("%s %s", id, locale)
            .isEqualTo(jpa.categoryExists(id, locale));
      }
    }
  }

  @Test
  void productsItemsAndOneItemInEveryLocale() {
    List<String> categories = categoryIds();
    for (String locale : LOCALES) {
      for (String category : categories) {
        for (OffsetLimit window : WINDOWS) {
          assertThat(mongo.products(category, locale, window))
              .as("products %s %s %s", category, locale, window.getOffset())
              .isEqualTo(jpa.products(category, locale, window));
        }
        for (var product : jpa.products(category, "en_US", new OffsetLimit(0, 100))) {
          assertThat(mongo.productExists(product.id(), locale))
              .isEqualTo(jpa.productExists(product.id(), locale));
          for (OffsetLimit window : WINDOWS) {
            assertThat(mongo.items(product.id(), locale, window))
                .as("items %s %s %s", product.id(), locale, window.getOffset())
                .isEqualTo(jpa.items(product.id(), locale, window));
          }
          for (ItemRow item : jpa.items(product.id(), "en_US", new OffsetLimit(0, 100))) {
            assertThat(mongo.item(item.itemId(), locale))
                .as("item %s %s", item.itemId(), locale)
                .isEqualTo(jpa.item(item.itemId(), locale));
          }
        }
      }
      assertThat(mongo.productExists("NONE", locale)).isFalse();
      assertThat(mongo.items("NONE", locale, new OffsetLimit(0, 10))).isEmpty();
      assertThat(mongo.item("NONE", locale)).isEmpty();
    }
  }

  static Stream<Arguments> searches() {
    List<List<String>> keywords =
        List.of(
            List.of("fish"),
            List.of("dog", "cat"),
            List.of("reptiles"),
            List.of("f%h"),
            List.of("w_ter"),
            List.of("%"),
            List.of("_"),
            List.of("\\%"),
            List.of("a.b"),
            List.of("(", "["),
            List.of("犬"),
            List.of("鱼", "猫"),
            List.of("amazon", "nothing-matches-this"),
            List.of("nothing-matches-this"),
            List.of(),
            List.of("\\"),
            List.of("a\\"),
            List.of("h\\"),
            List.of("a\\eb"),
            List.of("\\e"));
    return LOCALES.stream()
        .flatMap(locale ->
            keywords.stream().flatMap(k -> WINDOWS.stream().map(w -> Arguments.of(k, locale, w))));
  }

  @ParameterizedTest(name = "[{index}] {0} in {1}")
  @MethodSource("searches")
  void searchFindsTheSameItemsInTheSameOrder(
      List<String> keywords, String locale, OffsetLimit window) {
    assertThat(mongo.search(keywords, locale, window))
        .isEqualTo(jpa.search(keywords, locale, window));
  }
}
