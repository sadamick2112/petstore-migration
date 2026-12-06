package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.contract.support.BaseMessages;
import org.junit.jupiter.api.Test;

/** Reading the English base bundle for field-error texts (ADR-0016 addendum, review S3). */
class BaseMessagesTests {

  @Test
  void readsAKeyFromTheBaseBundle() {
    assertThat(BaseMessages.get("cart.quantity.max")).isEqualTo("The quantity can be at most 999.");
    assertThat(BaseMessages.get("signup.username.chars"))
        .isEqualTo("The user name cannot contain % or *.");
  }

  @Test
  void failsOnAMissingOrEmptyKey() {
    assertThatThrownBy(() -> BaseMessages.get("no.such.key"))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("no.such.key");
  }
}
