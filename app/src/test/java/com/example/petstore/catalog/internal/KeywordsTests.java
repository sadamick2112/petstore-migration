package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;

/** Search keyword parsing (design-spec §3, ADR-0019, FR-06 to FR-08). */
class KeywordsTests {

  @Test
  void splitsOnWhitespace() {
    assertThat(Keywords.parse("koi  tiger\tshark\n")).containsExactly("koi", "tiger", "shark");
  }

  @Test
  void lowerCasesKeywords() {
    assertThat(Keywords.parse("KOI TiGeR")).containsExactly("koi", "tiger");
  }

  @Test
  void lowerCasingIgnoresTheMachineLocale() {
    Locale previous = Locale.getDefault();
    try {
      Locale.setDefault(Locale.forLanguageTag("tr-TR"));
      assertThat(Keywords.parse("TITLE")).containsExactly("title");
    } finally {
      Locale.setDefault(previous);
    }
  }

  @Test
  void keepsWildcardsAsTyped() {
    assertThat(Keywords.parse("t_ger %")).containsExactly("t_ger", "%");
  }

  @Test
  void removesDuplicatesKeepingOrder() {
    assertThat(Keywords.parse("koi Koi tiger KOI")).containsExactly("koi", "tiger");
  }

  @Test
  void keepsOnlyTheFirstTenKeywords() {
    assertThat(Keywords.parse("a1 a2 a3 a4 a5 a6 a7 a8 a9 a10 a11 a12"))
        .containsExactly("a1", "a2", "a3", "a4", "a5", "a6", "a7", "a8", "a9", "a10");
  }

  @Test
  void aNullOrBlankQueryHasNoKeywords() {
    assertThat(Keywords.parse(null)).isEmpty();
    assertThat(Keywords.parse("")).isEmpty();
    assertThat(Keywords.parse(" \t ")).isEmpty();
  }
}
