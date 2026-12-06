package com.example.petstore.cart.internal;

import com.example.petstore.cart.CartLine;
import com.example.petstore.cart.CartService;
import com.example.petstore.cart.CartView;
import com.example.petstore.catalog.CatalogService;
import com.example.petstore.catalog.ItemView;
import com.example.petstore.shared.Currencies;
import com.example.petstore.shared.CurrentLocale;
import com.example.petstore.shared.NotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;

/** The session cart on top of {@code catalog}; prices are never stored (ADR-0020). */
@Service
class DefaultCartService implements CartService {

  private static final Locale FALLBACK = Locale.of("en", "US");

  private final Cart cart;
  private final CatalogService catalog;
  private final CurrentLocale currentLocale;

  /** {@code cart} is the session-scoped proxy, so the singleton always sees the current session. */
  DefaultCartService(Cart cart, CatalogService catalog, CurrentLocale currentLocale) {
    this.cart = cart;
    this.catalog = catalog;
    this.currentLocale = currentLocale;
  }

  @Override
  public CartView view() {
    Locale locale = currentLocale.get();
    Map<String, Integer> quantities = cart.quantities();
    List<CartLine> lines = new ArrayList<>(quantities.size());
    quantities.forEach((itemId, quantity) -> lines.add(line(itemId, quantity, locale)));
    return new CartView(
        List.copyOf(lines), lines.size(), CartTotals.of(lines, Currencies.forLocale(locale)));
  }

  private CartLine line(String itemId, int quantity, Locale locale) {
    try {
      ItemView item = catalog.item(itemId, locale);
      return new CartLine(
          itemId,
          item.productId(),
          item.categoryId(),
          attribute(item),
          item.productName(),
          quantity,
          item.listPrice(),
          true);
    } catch (NotFoundException missingInLocale) {
      // ADR-0020 addendum: keep the line, en_US text, no price.
      ItemView item = catalog.item(itemId, FALLBACK);
      return new CartLine(
          itemId,
          item.productId(),
          item.categoryId(),
          attribute(item),
          item.productName(),
          quantity,
          null,
          false);
    }
  }

  private static String attribute(ItemView item) {
    return item.attributes().isEmpty() ? "" : item.attributes().get(0);
  }

  @Override
  public void add(String itemId) {
    catalog.item(itemId, currentLocale.get());
    cart.add(itemId);
  }

  @Override
  public void remove(String itemId) {
    cart.remove(itemId);
  }

  @Override
  public void setQuantity(String itemId, int quantity) {
    cart.set(itemId, quantity);
  }

  @Override
  public void clear() {
    cart.clear();
  }
}
