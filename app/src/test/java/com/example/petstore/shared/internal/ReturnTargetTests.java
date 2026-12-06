package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Where {@code changelocale.do} returns to (design-spec §3, ADR-0018 and its addendum). */
class ReturnTargetTests {

  private static final String CTX = "/petstore";

  @Test
  void returnsToTheRefererPathAndQueryOfAKnownScreen() {
    assertThat(
            ReturnTarget.resolve(
                CTX, null, "http://localhost/petstore/category.screen?category_id=FISH&start=2"))
        .isEqualTo("/petstore/category.screen?category_id=FISH&start=2");
  }

  @Test
  void returnsToAKnownScreenWithoutAQuery() {
    assertThat(ReturnTarget.resolve(CTX, null, "https://shop.example:8443/petstore/cart.screen"))
        .isEqualTo("/petstore/cart.screen");
  }

  @Test
  void theReferringScreenParameterWinsOverTheReferer() {
    assertThat(
            ReturnTarget.resolve(
                CTX, "item.screen?item_id=EST-1", "http://localhost/petstore/cart.screen"))
        .isEqualTo("/petstore/item.screen?item_id=EST-1");
  }

  @Test
  void anUnusableReferringScreenFallsBackToTheReferer() {
    assertThat(ReturnTarget.resolve(CTX, "evil.screen", "http://localhost/petstore/cart.screen"))
        .isEqualTo("/petstore/cart.screen");
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(
      strings = {
        "",
        "not a uri",
        "http://localhost/petstore/no_such.screen",
        "http://localhost/petstore/cart.do",
        "http://localhost/other/cart.screen",
        "http://localhost/petstore/cart.screen/x",
        "http://localhost/petstore/../cart.screen",
        "http://localhost/petstore/cart.screen;jsessionid=1",
        "http://localhost/petstorecart.screen",
        "http://attacker.example/phish",
        "http://localhost/petstore/cart.screen?a b"
      })
  void otherwiseGoesToMain(String referer) {
    assertThat(ReturnTarget.resolve(CTX, null, referer)).isEqualTo("/petstore/main.screen");
  }

  @Test
  void theResultIsAlwaysALocalPathWhateverTheRefererHost() {
    // Only the path and query are used, so another host in the Referer cannot redirect off site.
    assertThat(ReturnTarget.resolve(CTX, null, "http://attacker.example/petstore/cart.screen?x=1"))
        .isEqualTo("/petstore/cart.screen?x=1");
  }

  @Test
  void anEncodedLineBreakInTheQueryStaysEncoded() {
    assertThat(
            ReturnTarget.resolve(
                CTX, null, "http://localhost/petstore/cart.screen?x=%0d%0aSet-Cookie:a=b#frag"))
        .isEqualTo("/petstore/cart.screen?x=%0d%0aSet-Cookie:a=b");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "http://evil.example/cart.screen",
        "//evil.example/cart.screen",
        "\\\\evil\\cart.screen",
        "javascript:alert(1)"
      })
  void aReferringScreenParameterIsNeverAHostOrScheme(String param) {
    assertThat(ReturnTarget.resolve(CTX, param, null)).isEqualTo("/petstore/main.screen");
  }

  @Test
  void worksWithTheRootContext() {
    assertThat(ReturnTarget.resolve("", null, "http://localhost/cart.screen?x=1"))
        .isEqualTo("/cart.screen?x=1");
    assertThat(ReturnTarget.resolve("", null, null)).isEqualTo("/main.screen");
  }
}
