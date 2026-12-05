package com.example.petstore.catalog;

import java.util.Locale;

/** One query API for screens, cart and REST (ADR-0019). Implemented in T-CATALOG. */
public interface CatalogService {

  Page<CategoryView> categories(Locale locale, int start, int count);

  Page<ProductView> products(String categoryId, Locale locale, int start, int count);

  Page<ItemView> items(String productId, Locale locale, int start, int count);

  /**
   * Returns the item in the locale.
   *
   * @throws com.example.petstore.shared.NotFoundException if there is no row in the locale
   */
  ItemView item(String itemId, Locale locale);

  Page<ItemView> search(String keywords, Locale locale, int start, int count);
}
