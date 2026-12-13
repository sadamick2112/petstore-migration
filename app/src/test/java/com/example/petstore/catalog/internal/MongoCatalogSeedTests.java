package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;

/** The generated MongoDB catalog seed (ADR-0024 addendum 2026-12-06, design-spec §14). */
class MongoCatalogSeedTests {

  private static ByteArrayResource json(String text) {
    return new ByteArrayResource(text.getBytes(StandardCharsets.UTF_8));
  }

  @Test
  void readsTheCommittedSeedWithTheLegacyCounts() {
    MongoCatalogSeed seed = MongoCatalogSeed.read(new ClassPathResource(MongoCatalogSeed.LOCATION));

    assertThat(seed.categories()).hasSize(5);
    assertThat(seed.products()).hasSize(16);
    assertThat(seed.items()).hasSize(28);
    assertThat(seed.locales()).containsExactly("en_US", "ja_JP", "zh_CN");
  }

  @Test
  void keepsPricesAsDecimal128WithTheirScale() {
    MongoCatalogSeed seed = MongoCatalogSeed.read(new ClassPathResource(MongoCatalogSeed.LOCATION));

    Document est1 = seed.items().getFirst();
    Document en = est1.get("details", Document.class).get("en_US", Document.class);
    assertThat(est1.getString("_id")).isEqualTo("EST-1");
    assertThat(en.get("listPrice")).isEqualTo(Decimal128.parse("16.50"));
  }

  @Test
  void ignoresTheDemoDataComment() {
    MongoCatalogSeed seed =
        MongoCatalogSeed.read(
            json(
                """
                {"_comment": "DEMO DATA", "categories": [{"_id": "A", "details": {}}],
                 "products": [], "items": []}
                """));

    assertThat(seed.categories()).hasSize(1);
    assertThat(seed.locales()).isEmpty();
  }

  @Test
  void aSeedWithoutACollectionIsAnError() {
    assertThatThrownBy(() -> MongoCatalogSeed.read(json("{\"categories\": []}")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("products");
  }

  @Test
  void anUnreadableSeedIsAnError() {
    assertThatThrownBy(() -> MongoCatalogSeed.read(new ClassPathResource("no/such/seed.json")))
        .isInstanceOf(IllegalStateException.class);
  }
}
