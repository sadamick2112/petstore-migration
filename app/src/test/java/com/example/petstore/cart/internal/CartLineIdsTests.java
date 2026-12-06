package com.example.petstore.cart.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.petstore.cart.CartLine;
import com.example.petstore.catalog.CatalogService;
import com.example.petstore.catalog.ItemView;
import com.example.petstore.shared.CurrentLocale;
import com.example.petstore.shared.Money;
import com.example.petstore.shared.NotFoundException;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/** T-ORDER: each line carries the product and category IDs the order needs (ADR-0020 addendum). */
class CartLineIdsTests {

  private static final Locale EN = Locale.of("en", "US");
  private static final Locale JA = Locale.of("ja", "JP");

  private final CatalogService catalog = mock(CatalogService.class);
  private final CurrentLocale currentLocale = mock(CurrentLocale.class);
  private final Cart cart = new Cart();
  private final DefaultCartService service = new DefaultCartService(cart, catalog, currentLocale);

  private static ItemView item(String id, String product, String category, Money price) {
    return new ItemView(id, product, category, "name", "d", "i", List.of(), price, price);
  }

  @Test
  void aPurchasableLineCarriesItsProductAndCategory() {
    when(currentLocale.get()).thenReturn(EN);
    when(catalog.item("EST-1", EN))
        .thenReturn(item("EST-1", "FI-SW-01", "FISH", Money.of("16.50", "USD")));
    cart.add("EST-1");

    CartLine line = service.view().lines().get(0);

    assertThat(line.productId()).isEqualTo("FI-SW-01");
    assertThat(line.categoryId()).isEqualTo("FISH");
  }

  @Test
  void aLineMissingInTheLocaleKeepsTheIdsOfTheFallbackItem() {
    when(currentLocale.get()).thenReturn(JA);
    when(catalog.item("EST-15", JA)).thenThrow(new NotFoundException("EST-15"));
    when(catalog.item("EST-15", EN))
        .thenReturn(item("EST-15", "FL-DSH-01", "CATS", Money.of("23.50", "USD")));
    cart.add("EST-15");

    CartLine line = service.view().lines().get(0);

    assertThat(line.purchasable()).isFalse();
    assertThat(line.productId()).isEqualTo("FL-DSH-01");
    assertThat(line.categoryId()).isEqualTo("CATS");
  }
}
