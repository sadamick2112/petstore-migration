package com.example.petstore.catalog.internal;

import com.example.petstore.catalog.ItemView;
import com.example.petstore.shared.Currencies;
import com.example.petstore.shared.Money;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Maps a joined row to an {@link ItemView}. Legacy swapped {@code category} and {@code productId}
 * for product-page items ({@code GenericCatalogDAO.java:319-323}); here every field goes to its own
 * place (NFR-21, AUD-49). Prices take the currency of the locale (design-spec §7).
 */
final class ItemMapper {

  private ItemMapper() {}

  static ItemView toView(ItemRow row, Locale locale) {
    Currency currency = Currencies.forLocale(locale);
    List<String> attributes =
        Stream.of(row.attr1(), row.attr2(), row.attr3(), row.attr4(), row.attr5())
            .filter(a -> a != null)
            .toList();
    return new ItemView(
        row.itemId(),
        row.productId(),
        row.categoryId(),
        row.productName(),
        row.description(),
        row.image(),
        attributes,
        new Money(row.listPrice(), currency),
        new Money(row.unitCost(), currency));
  }
}
