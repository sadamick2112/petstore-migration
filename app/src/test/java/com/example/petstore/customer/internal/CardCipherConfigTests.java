package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.shared.NonceSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * The startup check for the card key (NFR-11, ADR-0013 addendum): fail fast, never show the value.
 */
class CardCipherConfigTests {

  /** A labeled test-only key: Base64 of 32 times the letter A. Not a secret. */
  private static final String VALID = "QUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUE=";

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withUserConfiguration(CardCipherConfig.class)
          .withBean(NonceSource.class, () -> length -> new byte[length]);

  @Test
  void aValidKeyCreatesTheCipher() {
    runner
        .withPropertyValues("petstore.card-key=" + VALID)
        .run(context -> assertThat(context).hasSingleBean(CardCipher.class));
  }

  @Test
  void aMissingKeyStopsStartup() {
    runner.run(context ->
        assertThat(context.getStartupFailure())
            .hasRootCauseInstanceOf(IllegalStateException.class)
            .rootCause()
            .hasMessageContaining("PETSTORE_CARD_KEY is missing"));
  }

  @Test
  void aBlankKeyStopsStartup() {
    runner.withPropertyValues("petstore.card-key=").run(context -> assertThat(context).hasFailed());
  }

  @Test
  void aKeyOfTheWrongLengthStopsStartupWithoutShowingIt() {
    String shortKey = "c2hvcnQ="; // "short"
    runner
        .withPropertyValues("petstore.card-key=" + shortKey)
        .run(context -> {
          assertThat(context).hasFailed();
          assertThat(context.getStartupFailure().toString()).doesNotContain(shortKey);
        });
  }
}
