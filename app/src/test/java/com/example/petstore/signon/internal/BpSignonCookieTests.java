package com.example.petstore.signon.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The {@code bp_signon} cookie writer (ADR-0014, FR-29, FR-30). */
class BpSignonCookieTests {

  @Test
  void rememberWritesTheUsernameFor31Days() {
    String header = new BpSignonCookie(false).remember("shopper").toString();

    assertThat(header).startsWith("bp_signon=shopper;").contains("Max-Age=2678400");
  }

  @Test
  void rememberIsHttpOnlyAndSameSiteLax() {
    String header = new BpSignonCookie(false).remember("shopper").toString();

    assertThat(header).contains("HttpOnly").contains("SameSite=Lax");
  }

  @Test
  void secureOnlyWhenConfigured() {
    assertThat(new BpSignonCookie(false).remember("u").toString()).doesNotContain("Secure");
    assertThat(new BpSignonCookie(true).remember("u").toString()).contains("Secure");
  }

  @Test
  void theValueIsUrlEncoded() {
    String header = new BpSignonCookie(false).remember("a b;c,é").toString();

    assertThat(header).startsWith("bp_signon=a%20b%3Bc%2C%C3%A9;");
  }

  @Test
  void forgetExpiresTheCookieNow() {
    String header = new BpSignonCookie(true).forget().toString();

    assertThat(header)
        .startsWith("bp_signon=;")
        .contains("Max-Age=0")
        .contains("HttpOnly")
        .contains("SameSite=Lax")
        .contains("Secure");
  }

  @Test
  void readDecodesTheValue() {
    assertThat(BpSignonCookie.read("a%20b%3Bc%2C%C3%A9")).isEqualTo("a b;c,é");
  }

  @Test
  void readOfAMissingOrEmptyCookieIsNull() {
    assertThat(BpSignonCookie.read(null)).isNull();
    assertThat(BpSignonCookie.read("")).isNull();
  }

  @Test
  void readOfAMalformedValueFallsBackToNothing() {
    assertThat(BpSignonCookie.read("%zz")).isNull();
  }
}
