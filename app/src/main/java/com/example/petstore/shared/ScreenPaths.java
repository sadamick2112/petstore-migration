package com.example.petstore.shared;

import java.util.Set;

/**
 * The known screens of the application: the {@code *.screen} paths of design-spec §2. They are the
 * only places {@code changelocale.do} returns to (FR-16, ADR-0018). Names have no leading slash.
 */
public final class ScreenPaths {

  private static final Set<String> SCREENS =
      Set.of(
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
          "general_error.screen");

  private ScreenPaths() {}

  /** Returns whether the name (for example {@code cart.screen}) is a known screen. */
  public static boolean isKnown(String name) {
    return name != null && SCREENS.contains(name);
  }

  /** Returns every known screen name. */
  public static Set<String> all() {
    return SCREENS;
  }
}
