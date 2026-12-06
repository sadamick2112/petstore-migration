package com.example.petstore.catalog.internal;

import com.example.petstore.catalog.CatalogService;
import com.example.petstore.catalog.ItemView;
import com.example.petstore.catalog.Page;
import com.example.petstore.shared.CurrentLocale;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The catalog screens on the legacy URLs (design-spec §2): home, category, product, item and
 * search. Paging parameters go through {@link PageParams} (FR-09). A category, product or item with
 * no row in the current locale ends in {@code NotFoundException}, which the shared handler turns
 * into the localized 404 (FR-11).
 */
@Controller
class CatalogController {

  private final CatalogService catalog;
  private final CurrentLocale currentLocale;

  CatalogController(CatalogService catalog, CurrentLocale currentLocale) {
    this.catalog = catalog;
    this.currentLocale = currentLocale;
  }

  @GetMapping("/main.screen")
  String main() {
    return "catalog/main";
  }

  @GetMapping("/category.screen")
  String category(
      @RequestParam("category_id") String categoryId,
      @RequestParam(name = "start", required = false) String start,
      @RequestParam(name = "count", required = false) String count,
      Model model) {
    PageParams params = PageParams.of(start, count);
    Locale locale = currentLocale.get();
    var page = catalog.products(categoryId, locale, params.start(), params.count());
    model.addAttribute("categoryId", categoryId);
    model.addAttribute("products", page.items());
    model.addAttribute("nav", PageNav.of(page));
    return "catalog/category";
  }

  @GetMapping("/product.screen")
  String product(
      @RequestParam("product_id") String productId,
      @RequestParam(name = "start", required = false) String start,
      @RequestParam(name = "count", required = false) String count,
      Model model) {
    PageParams params = PageParams.of(start, count);
    Page<ItemView> page =
        catalog.items(productId, currentLocale.get(), params.start(), params.count());
    model.addAttribute("productId", productId);
    model.addAttribute("items", page.items());
    model.addAttribute("nav", PageNav.of(page));
    return "catalog/product";
  }

  @GetMapping("/item.screen")
  String item(@RequestParam("item_id") String itemId, Model model) {
    model.addAttribute("item", catalog.item(itemId, currentLocale.get()));
    return "catalog/item";
  }

  @GetMapping("/search.screen")
  String search(
      @RequestParam(name = "keywords", required = false) String keywords,
      @RequestParam(name = "start", required = false) String start,
      @RequestParam(name = "count", required = false) String count,
      Model model) {
    PageParams params = PageParams.of(start, count);
    Page<ItemView> page =
        catalog.search(keywords, currentLocale.get(), params.start(), params.count());
    model.addAttribute("keywords", keywords == null ? "" : keywords);
    model.addAttribute("items", page.items());
    model.addAttribute("nav", PageNav.of(page));
    return "catalog/search";
  }
}
