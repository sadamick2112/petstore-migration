package com.example.petstore.catalog.internal;

import com.example.petstore.catalog.Page;
import java.util.List;
import java.util.function.Function;

/** The {@code Page} schema of design-spec §4. */
record PageBody<T>(int start, int count, boolean hasNext, List<T> items) {

  static <S, T> PageBody<T> of(Page<S> page, PageParams params, Function<S, T> map) {
    return new PageBody<>(
        page.start(), params.count(), page.hasNext(), page.items().stream().map(map).toList());
  }
}
