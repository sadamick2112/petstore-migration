package com.example.petstore.catalog.internal;

import com.example.petstore.catalog.CatalogService;
import com.example.petstore.catalog.CategoryView;
import com.example.petstore.catalog.ItemView;
import com.example.petstore.catalog.Page;
import com.example.petstore.catalog.ProductView;
import com.example.petstore.shared.NotFoundException;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The one catalog query API for screens, cart and REST (ADR-0019). Every call is one read-only
 * transaction; nothing is cached, and no transaction spans page rendering (NFR-09, NFR-21). Pages
 * are read with {@code count + 1} rows to find out whether another page follows. A {@link
 * NotFoundException} is an answer, not a failure: it does not mark a calling transaction
 * rollback-only, because the cart handles it inside the checkout transaction (FR-56, T-ORDER).
 */
@Service
@Transactional(readOnly = true, noRollbackFor = NotFoundException.class)
class DefaultCatalogService implements CatalogService {

  private final CatalogRepository repository;

  DefaultCatalogService(CatalogRepository repository) {
    this.repository = repository;
  }

  @Override
  public Page<CategoryView> categories(Locale locale, int start, int count) {
    check(start, count);
    List<CategoryView> rows = repository.categories(tag(locale), window(start, count));
    return page(rows, start, count, Function.identity());
  }

  @Override
  public Page<ProductView> products(String categoryId, Locale locale, int start, int count) {
    check(start, count);
    List<ProductView> rows = repository.products(categoryId, tag(locale), window(start, count));
    if (rows.isEmpty() && !repository.categoryExists(categoryId, tag(locale))) {
      throw new NotFoundException("No category " + categoryId + " in " + locale);
    }
    return page(rows, start, count, Function.identity());
  }

  @Override
  public Page<ItemView> items(String productId, Locale locale, int start, int count) {
    check(start, count);
    List<ItemRow> rows = repository.items(productId, tag(locale), window(start, count));
    if (rows.isEmpty() && !repository.productExists(productId, tag(locale))) {
      throw new NotFoundException("No product " + productId + " in " + locale);
    }
    return page(rows, start, count, row -> ItemMapper.toView(row, locale));
  }

  @Override
  public ItemView item(String itemId, Locale locale) {
    return repository
        .item(itemId, tag(locale))
        .map(row -> ItemMapper.toView(row, locale))
        .orElseThrow(() -> new NotFoundException("No item " + itemId + " in " + locale));
  }

  @Override
  public Page<ItemView> search(String keywords, Locale locale, int start, int count) {
    check(start, count);
    List<String> parsed = Keywords.parse(keywords);
    if (parsed.isEmpty()) {
      return new Page<>(List.of(), start, false);
    }
    List<ItemRow> rows = repository.search(parsed, tag(locale), window(start, count));
    return page(rows, start, count, row -> ItemMapper.toView(row, locale));
  }

  private static <R, T> Page<T> page(List<R> rows, int start, int count, Function<R, T> map) {
    boolean hasNext = rows.size() > count;
    List<T> items = rows.stream().limit(count).map(map).toList();
    return new Page<>(items, start, hasNext);
  }

  private static OffsetLimit window(int start, int count) {
    return new OffsetLimit(start, count + 1);
  }

  private static String tag(Locale locale) {
    return locale.toString();
  }

  private static void check(int start, int count) {
    if (start < 0 || count < 1) {
      throw new IllegalArgumentException("start must be >= 0 and count >= 1");
    }
  }
}
