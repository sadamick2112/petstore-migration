package com.example.petstore.catalog.internal;

import com.example.petstore.catalog.CatalogService;
import com.example.petstore.catalog.CategoryView;
import com.example.petstore.catalog.ProductView;
import com.example.petstore.shared.CurrentLocale;
import java.util.function.Function;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The catalog endpoints of {@code /api/v1} (design-spec §4, ADR-0004), through the same {@link
 * CatalogService} as the screens. The locale is the session locale, or the {@code locale} parameter
 * for that one request (FR-17). Errors are mapped by the shared REST handler.
 */
@RestController
@RequestMapping("/api/v1")
class CatalogApiController {

  private final CatalogService catalog;
  private final CurrentLocale locale;

  CatalogApiController(CatalogService catalog, CurrentLocale locale) {
    this.catalog = catalog;
    this.locale = locale;
  }

  @GetMapping("/categories")
  PageBody<CategoryView> categories(
      @RequestParam(required = false) String start, @RequestParam(required = false) String count) {
    PageParams params = PageParams.of(start, count);
    var page = catalog.categories(locale.get(), params.start(), params.count());
    return PageBody.of(page, params, Function.identity());
  }

  @GetMapping("/categories/{categoryId}/products")
  PageBody<ProductView> products(
      @PathVariable String categoryId,
      @RequestParam(required = false) String start,
      @RequestParam(required = false) String count) {
    PageParams params = PageParams.of(start, count);
    var page = catalog.products(categoryId, locale.get(), params.start(), params.count());
    return PageBody.of(page, params, Function.identity());
  }

  @GetMapping("/products/{productId}/items")
  PageBody<ItemBody> items(
      @PathVariable String productId,
      @RequestParam(required = false) String start,
      @RequestParam(required = false) String count) {
    PageParams params = PageParams.of(start, count);
    var page = catalog.items(productId, locale.get(), params.start(), params.count());
    return PageBody.of(page, params, ItemBody::of);
  }

  @GetMapping("/items/{itemId}")
  ItemBody item(@PathVariable String itemId) {
    return ItemBody.of(catalog.item(itemId, locale.get()));
  }

  @GetMapping("/search")
  PageBody<ItemBody> search(
      @RequestParam(required = false) String keywords,
      @RequestParam(required = false) String start,
      @RequestParam(required = false) String count) {
    PageParams params = PageParams.of(start, count);
    var page = catalog.search(keywords, locale.get(), params.start(), params.count());
    return PageBody.of(page, params, ItemBody::of);
  }
}
