package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** An offset that need not be a multiple of the page size (design-spec §3: LIMIT/OFFSET). */
class OffsetLimitTests {

  @Test
  void exposesTheOffsetAndTheSize() {
    OffsetLimit page = new OffsetLimit(3, 2);

    assertThat(page.getOffset()).isEqualTo(3);
    assertThat(page.getPageSize()).isEqualTo(2);
    assertThat(page.isPaged()).isTrue();
    assertThat(page.getSort().isUnsorted()).isTrue();
  }

  @Test
  void rejectsANegativeOffsetAndANonPositiveSize() {
    assertThatThrownBy(() -> new OffsetLimit(-1, 2)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new OffsetLimit(0, 0)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void navigatesByWholePages() {
    OffsetLimit page = new OffsetLimit(3, 2);

    assertThat(page.next().getOffset()).isEqualTo(5);
    assertThat(page.previousOrFirst().getOffset()).isEqualTo(1);
    assertThat(new OffsetLimit(1, 2).previousOrFirst().getOffset()).isZero();
    assertThat(page.first().getOffset()).isZero();
    assertThat(page.hasPrevious()).isTrue();
    assertThat(new OffsetLimit(0, 2).hasPrevious()).isFalse();
  }
}
