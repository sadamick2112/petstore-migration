package com.example.petstore.shared.internal;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * The supported locales and the default, from {@code petstore.locales} and {@code
 * petstore.default-locale} (NFR-22, design-spec §11).
 */
@ConfigurationProperties("petstore")
record LocaleSettings(List<String> locales, String defaultLocale) {

  LocaleSettings {
    locales = List.copyOf(locales);
    if (!locales.contains(defaultLocale)) {
      throw new IllegalArgumentException(
          "petstore.default-locale " + defaultLocale + " is not in petstore.locales " + locales);
    }
  }

  /** The locale for a supported code such as {@code ja_JP}, or empty. */
  Optional<Locale> parse(String code) {
    if (code == null || !locales.contains(code)) {
      return Optional.empty();
    }
    return Optional.ofNullable(StringUtils.parseLocale(code));
  }

  /** The locale for a supported code, otherwise the default (FR-14). */
  Locale parseOrDefault(String code) {
    return parse(code).orElseGet(this::defaultAsLocale);
  }

  Locale defaultAsLocale() {
    return StringUtils.parseLocale(defaultLocale);
  }

  boolean supports(Locale locale) {
    return locale != null && locales.contains(locale.toString());
  }
}
