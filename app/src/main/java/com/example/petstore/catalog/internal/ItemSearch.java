package com.example.petstore.catalog.internal;

import java.util.List;
import org.springframework.data.domain.Pageable;

/** The dynamic part of {@link CatalogRepository}: one OR group per keyword. */
interface ItemSearch {

  /**
   * Items of the locale where ANY keyword is contained (SQL {@code like %kw%}, wildcards as typed)
   * in the product name, the category ID or the item description, all lower-cased. Order: item ID.
   */
  List<ItemRow> search(List<String> keywords, String locale, Pageable page);
}
