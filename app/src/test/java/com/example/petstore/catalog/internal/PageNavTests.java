package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.catalog.Page;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Previous and next links, as legacy {@code Page.java:45-94} computed them (FR-03, FR-04). */
class PageNavTests {

  @Test
  void firstPageWithMoreHasOnlyNext() {
    PageNav nav = PageNav.of(new Page<>(List.of("a", "b"), 0, true));

    assertThat(nav.hasPrevious()).isFalse();
    assertThat(nav.hasNext()).isTrue();
    assertThat(nav.nextStart()).isEqualTo(2);
    assertThat(nav.nextCount()).isEqualTo(2);
  }

  @Test
  void middlePageHasBoth() {
    PageNav nav = PageNav.of(new Page<>(List.of("a", "b"), 1, true));

    assertThat(nav.hasPrevious()).isTrue();
    assertThat(nav.previousStart()).isZero();
    assertThat(nav.nextStart()).isEqualTo(3);
  }

  @Test
  void previousStartIsStartMinusPageSizeButNotBelowZero() {
    assertThat(PageNav.of(new Page<>(List.of("a", "b"), 2, false)).previousStart()).isZero();
    assertThat(PageNav.of(new Page<>(List.of("a", "b"), 5, false)).previousStart()).isEqualTo(3);
  }

  @Test
  void lastPageHasNoNext() {
    PageNav nav = PageNav.of(new Page<>(List.of("a"), 2, false));

    assertThat(nav.hasNext()).isFalse();
    assertThat(nav.hasPrevious()).isTrue();
  }

  @Test
  void nextCountIsTheNumberOfItemsOnThePage() {
    assertThat(PageNav.of(new Page<>(List.of("a", "b", "c"), 0, true)).nextCount()).isEqualTo(3);
  }

  @Test
  void previousLinkAlwaysAsksForTwoItems() {
    assertThat(PageNav.of(new Page<>(List.of("a"), 5, false)).getPreviousCount()).isEqualTo(2);
  }
}
