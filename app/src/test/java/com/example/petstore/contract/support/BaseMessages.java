package com.example.petstore.contract.support;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * English texts of the base bundle {@code messages.properties}, for the field errors that are new
 * in the migration and have no legacy text (design-spec §8, ADR-0016 addendum "how contract tests
 * recognize a field error"). Only these new texts may be read here; legacy texts come from {@link
 * LegacyText}.
 */
public final class BaseMessages {

  private BaseMessages() {}

  /** The text of a key. Fails if the key is missing or empty. */
  public static String get(String key) {
    Properties messages = new Properties();
    try (InputStream in = BaseMessages.class.getResourceAsStream("/messages.properties")) {
      if (in == null) {
        throw new AssertionError("No messages.properties on the classpath");
      }
      messages.load(new InputStreamReader(in, StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    String text = messages.getProperty(key);
    if (text == null || text.isEmpty()) {
      throw new AssertionError("No base message " + key);
    }
    return text;
  }
}
