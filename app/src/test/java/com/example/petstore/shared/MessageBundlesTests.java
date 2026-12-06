package com.example.petstore.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * The message bundles extracted from the legacy JSPs (T-BUNDLES; ADR-0003 and its addendum;
 * design-spec §7).
 */
class MessageBundlesTests {

  private static final Map<String, String> BUNDLES =
      Map.of(
          "en_US", "messages.properties",
          "ja_JP", "messages_ja_JP.properties",
          "zh_CN", "messages_zh_CN.properties");

  /** Strings new in this migration: design-spec §8 (validation) and §10 (error pages). */
  private static final List<String> NEW_KEYS =
      List.of(
          "not_found.title",
          "not_found.message",
          "general_error.correlation_id",
          "signup.username.required",
          "signup.username.size",
          "signup.username.chars",
          "signup.password.required",
          "signup.password.size",
          "signup.password2.match",
          "contact.familyName.required",
          "contact.givenName.required",
          "contact.street1.required",
          "contact.city.required",
          "contact.state.required",
          "contact.state.invalid",
          "contact.zip.required",
          "contact.country.invalid",
          "contact.phone.required",
          "contact.email.format",
          "card.number.required",
          "card.number.format",
          "card.type.invalid",
          "card.expiryMonth.invalid",
          "card.expiryYear.invalid",
          "profile.language.invalid",
          "profile.favoriteCategory.invalid",
          "cart.quantity.max");

  private static byte[] resource(String name) {
    try (InputStream in = MessageBundlesTests.class.getClassLoader().getResourceAsStream(name)) {
      assertThat(in).as("classpath resource %s", name).isNotNull();
      return in.readAllBytes();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static Properties bundle(String locale) {
    Properties properties = new Properties();
    try (InputStreamReader reader =
        new InputStreamReader(
            new ByteArrayInputStream(resource(BUNDLES.get(locale))), StandardCharsets.UTF_8)) {
      properties.load(reader);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return properties;
  }

  /** locale -> keys allowed to be empty (an element that does not exist in that locale). */
  private static Map<String, Set<String>> allowedEmpty() {
    Map<String, Set<String>> allowed = new TreeMap<>();
    String[] lines =
        new String(resource("i18n/empty-keys.tsv"), StandardCharsets.UTF_8).split("\n");
    for (int i = 1; i < lines.length; i++) {
      String[] cells = lines[i].split("\t");
      assertThat(cells).as("empty-keys.tsv line %d: locale, key, evidence", i + 1).hasSize(3);
      allowed.computeIfAbsent(cells[0], l -> new TreeSet<>()).add(cells[1]);
    }
    return allowed;
  }

  @Test
  void everyJaAndZhKeyExistsInTheBaseBundle() {
    Set<String> base = bundle("en_US").stringPropertyNames();
    for (String locale : List.of("ja_JP", "zh_CN")) {
      assertThat(base).as("base keys").containsAll(bundle(locale).stringPropertyNames());
    }
  }

  @Test
  void noValueIsEmptyUnlessTheElementIsAbsentInThatLocale() {
    Map<String, Set<String>> allowed = allowedEmpty();
    for (String locale : BUNDLES.keySet()) {
      Properties properties = bundle(locale);
      Set<String> empty = new TreeSet<>();
      for (String key : properties.stringPropertyNames()) {
        if (properties.getProperty(key).isBlank()) {
          empty.add(key);
        }
      }
      assertThat(empty)
          .as("empty values in %s", locale)
          .isEqualTo(allowed.getOrDefault(locale, Set.of()));
    }
  }

  @Test
  void bundlesAreStrictUtf8WithNoDuplicateKeys() {
    for (String name : BUNDLES.values()) {
      String text;
      try {
        text =
            StandardCharsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(resource(name)))
                .toString();
      } catch (CharacterCodingException e) {
        throw new AssertionError(name + " is not valid UTF-8", e);
      }
      Set<String> seen = new HashSet<>();
      List<String> duplicates = new ArrayList<>();
      for (String line : text.split("\n")) {
        if (line.isBlank() || line.startsWith("#")) {
          continue;
        }
        String key = line.substring(0, line.indexOf('='));
        if (!seen.add(key)) {
          duplicates.add(key);
        }
      }
      assertThat(duplicates).as("duplicate keys in %s", name).isEmpty();
    }
  }

  @Test
  void stringsNewInThisMigrationAreInTheBaseBundleOnly() {
    Properties base = bundle("en_US");
    for (String key : NEW_KEYS) {
      assertThat(base.getProperty(key)).as(key).isNotBlank();
    }
    for (String locale : List.of("ja_JP", "zh_CN")) {
      assertThat(bundle(locale).stringPropertyNames())
          .as("new keys in %s", locale)
          .doesNotContainAnyElementsOf(NEW_KEYS);
    }
  }

  @Test
  void everyScreenHasATitleInTheBaseBundle() {
    Properties base = bundle("en_US");
    List<String> screens =
        List.of(
            "main",
            "cart",
            "category",
            "product",
            "item",
            "update_customer",
            "search",
            "create_customer",
            "order_complete",
            "customer",
            "enter_order_information",
            "signoff",
            "signon_welcome",
            "signon",
            "duplicate_account",
            "signon_error",
            "cart_empty_order_error",
            "general_error",
            "not_found");
    for (String screen : screens) {
      String key = screen.equals("not_found") ? "not_found.title" : screen + ".title";
      assertThat(base.getProperty(key)).as(key).isNotBlank();
    }
  }
}
