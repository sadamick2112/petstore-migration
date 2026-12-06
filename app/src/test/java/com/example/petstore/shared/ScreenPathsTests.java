package com.example.petstore.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** The known-screen allow-list of design-spec §2: the {@code *.screen} paths only. */
class ScreenPathsTests {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "main.screen",
        "category.screen",
        "product.screen",
        "item.screen",
        "search.screen",
        "signon.screen",
        "signon_error.screen",
        "signon_welcome.screen",
        "duplicate_account.screen",
        "create_customer.screen",
        "customer.screen",
        "update_customer.screen",
        "cart.screen",
        "enter_order_information.screen",
        "cart_empty_order_error.screen",
        "general_error.screen"
      })
  void everyScreenOfTheUrlCatalogIsKnown(String screen) {
    assertThat(ScreenPaths.isKnown(screen)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "cart.do",
        "order.do",
        "changelocale.do",
        "no_such.screen",
        "/cart.screen",
        "cart.screen/",
        "cart.screen/x",
        "../cart.screen",
        "CART.SCREEN",
        "cart.screen;jsessionid=1",
        "cart.screen?x=1"
      })
  void anythingElseIsUnknown(String path) {
    assertThat(ScreenPaths.isKnown(path)).isFalse();
  }

  @ParameterizedTest
  @NullAndEmptySource
  void nullAndEmptyAreUnknown(String path) {
    assertThat(ScreenPaths.isKnown(path)).isFalse();
  }

  @Test
  void theListIsAllScreens() {
    assertThat(ScreenPaths.all()).allMatch(name -> name.endsWith(".screen")).hasSize(16);
  }
}
