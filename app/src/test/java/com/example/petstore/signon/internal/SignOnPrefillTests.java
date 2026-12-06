package com.example.petstore.signon.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/** Demo pre-fill is off by default and in prod (NFR-30, ADR-0026); the cookie always wins. */
class SignOnPrefillTests {

  private static SignOnPrefill withFlag(String flag) {
    MockEnvironment env =
        new MockEnvironment()
            .withProperty("petstore.demo.username", "demo-user")
            .withProperty("petstore.demo.password", "demo-pass");
    if (flag != null) {
      env.setProperty("petstore.demo-prefill", flag);
    }
    return SignOnPrefill.from(env);
  }

  @Test
  void isOffWhenTheFlagIsNotSet() {
    SignOnPrefill prefill = withFlag(null);

    assertThat(prefill.enabled()).isFalse();
    assertThat(prefill.username(null)).isEmpty();
    assertThat(prefill.password(null)).isEmpty();
  }

  @Test
  void isOffWhenTheFlagIsFalseEvenIfDemoValuesExist() {
    SignOnPrefill prefill = withFlag("false");

    assertThat(prefill.username(null)).isEmpty();
    assertThat(prefill.password(null)).isEmpty();
  }

  @Test
  void usesTheDemoAccountWhenTheFlagIsOn() {
    SignOnPrefill prefill = withFlag("true");

    assertThat(prefill.username(null)).isEqualTo("demo-user");
    assertThat(prefill.password(null)).isEqualTo("demo-pass");
    assertThat(prefill.rememberChecked(null)).isFalse();
  }

  @Test
  void theCookieUserWinsAndComesWithNoPassword() {
    SignOnPrefill prefill = withFlag("true");

    assertThat(prefill.username("shopper")).isEqualTo("shopper");
    assertThat(prefill.password("shopper")).isEmpty();
    assertThat(prefill.rememberChecked("shopper")).isTrue();
  }

  @Test
  void theCookieUserIsUsedWithTheFlagOffToo() {
    SignOnPrefill prefill = withFlag("false");

    assertThat(prefill.username("shopper")).isEqualTo("shopper");
    assertThat(prefill.password("shopper")).isEmpty();
  }

  @Test
  void toStringHidesThePassword() {
    assertThat(withFlag("true").toString()).doesNotContain("demo-pass");
  }
}
