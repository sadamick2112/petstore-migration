package com.example.petstore.contract.support;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The legacy visible texts per locale: {@code contract/text/<locale>.tsv} (design-spec §13),
 * generated from the legacy JSPs by {@code scripts/extract_bundles.py}, not from the bundles. Each
 * row is {@code key, text, source}; the source column cites the legacy file and line.
 */
public final class LegacyText {

  private LegacyText() {}

  /** All texts of a locale ({@code en_US}, {@code ja_JP}, {@code zh_CN}), in table order. */
  public static Map<String, String> of(String locale) {
    String resource = "/contract/text/" + locale + ".tsv";
    try (InputStream in = LegacyText.class.getResourceAsStream(resource)) {
      if (in == null) {
        throw new AssertionError("No legacy text table for locale " + locale + ": " + resource);
      }
      Map<String, String> texts = new LinkedHashMap<>();
      String[] lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n");
      for (int i = 1; i < lines.length; i++) {
        String[] columns = lines[i].split("\t", -1);
        if (columns.length >= 2) {
          texts.put(columns[0], columns[1]);
        }
      }
      return Collections.unmodifiableMap(texts);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** One text. Fails if the key is not in the locale's table. */
  public static String get(String locale, String key) {
    String text = of(locale).get(key);
    if (text == null) {
      throw new AssertionError("No legacy text " + key + " for locale " + locale);
    }
    return text;
  }

  /** The texts whose key starts with {@code <screen>.}, in table order. */
  public static Map<String, String> screen(String locale, String screen) {
    Map<String, String> texts = new LinkedHashMap<>();
    of(locale)
        .forEach((key, text) -> {
          if (key.startsWith(screen + ".")) {
            texts.put(key, text);
          }
        });
    return Collections.unmodifiableMap(texts);
  }
}
