package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

/**
 * The labeled demo card key exists in the {@code dev} and {@code test} profile files and follows
 * the key rule; {@code prod} and the defaults hold none (NFR-11, ADR-0013 addendum, NFR-12).
 */
class DemoKeyConfigurationTests {

  private static Object cardKey(String file) throws IOException {
    List<PropertySource<?>> sources =
        new YamlPropertySourceLoader().load(file, new ClassPathResource(file));
    return sources.stream()
        .map(source -> source.getProperty("petstore.card-key"))
        .filter(java.util.Objects::nonNull)
        .findFirst()
        .orElse(null);
  }

  @ParameterizedTest
  @ValueSource(strings = {"application-dev.yml", "application-test.yml"})
  void devAndTestHaveAValidDemoKey(String file) throws IOException {
    Object key = cardKey(file);

    assertThat(key).isInstanceOf(String.class);
    assertThat(CardKey.parse((String) key).bytes()).hasSize(32);
  }

  @ParameterizedTest
  @ValueSource(strings = {"application-prod.yml"})
  void prodHoldsNoKey(String file) throws IOException {
    assertThat(cardKey(file)).isNull();
  }

  @org.junit.jupiter.api.Test
  void theDefaultsReadTheKeyFromTheEnvironmentOnly() throws IOException {
    assertThat(cardKey("application.yml")).isEqualTo("${PETSTORE_CARD_KEY}");
  }
}
