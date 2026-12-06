package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/** The supported locales and the default (NFR-22, design-spec §11). */
class LocaleSettingsTests {

  private final LocaleSettings settings =
      new LocaleSettings(List.of("en_US", "ja_JP", "zh_CN"), "en_US");

  @Test
  void parsesSupportedCodes() {
    assertThat(settings.parse("ja_JP")).contains(Locale.of("ja", "JP"));
    assertThat(settings.parse("zh_CN")).contains(Locale.of("zh", "CN"));
  }

  @Test
  void rejectsUnknownCodes() {
    assertThat(settings.parse("fr_FR")).isEmpty();
    assertThat(settings.parse("ja")).isEmpty();
    assertThat(settings.parse("ja_jp")).isEmpty();
    assertThat(settings.parse("")).isEmpty();
    assertThat(settings.parse(null)).isEmpty();
  }

  @Test
  void orUnknownFallsBackToTheDefault() {
    assertThat(settings.parseOrDefault("fr_FR")).isEqualTo(Locale.US);
    assertThat(settings.parseOrDefault(null)).isEqualTo(Locale.US);
    assertThat(settings.parseOrDefault("ja_JP")).isEqualTo(Locale.JAPAN);
  }

  @Test
  void theDefaultMustBeSupported() {
    assertThatThrownBy(() -> new LocaleSettings(List.of("ja_JP"), "en_US"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
