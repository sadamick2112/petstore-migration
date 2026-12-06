package com.example.petstore.catalog.internal;

import com.example.petstore.catalog.Page;

/**
 * Previous and next links of a listing, as legacy {@code Page.java:45-94} computed them: the next
 * page starts at {@code start + size} and asks for {@code size} items; the previous page starts at
 * {@code max(start - size, 0)} and always asks for 2 ({@code category.jsp:124-135}).
 */
record PageNav(
    boolean hasPrevious, int previousStart, boolean hasNext, int nextStart, int nextCount) {

  static final int PREVIOUS_COUNT = 2;

  /** The {@code count} of the Previous link, read by the templates as {@code nav.previousCount}. */
  public int getPreviousCount() {
    return PREVIOUS_COUNT;
  }

  static PageNav of(Page<?> page) {
    int size = page.items().size();
    return new PageNav(
        page.start() > 0,
        Math.max(page.start() - size, 0),
        page.hasNext(),
        page.start() + size,
        size);
  }
}
