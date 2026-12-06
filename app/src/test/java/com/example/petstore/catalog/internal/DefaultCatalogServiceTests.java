package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.petstore.catalog.CategoryView;
import com.example.petstore.catalog.ItemView;
import com.example.petstore.catalog.Page;
import com.example.petstore.catalog.ProductView;
import com.example.petstore.shared.NotFoundException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;

/**
 * Paging, search and not-in-locale rules of the catalog service (design-spec §3, ADR-0018/0019).
 */
class DefaultCatalogServiceTests {

  private final CatalogRepository repository = mock(CatalogRepository.class);
  private final DefaultCatalogService service = new DefaultCatalogService(repository);

  private static CategoryView category(String id) {
    return new CategoryView(id, id, "i.gif", null);
  }

  private static ProductView product(String id) {
    return new ProductView(id, "FISH", id, "p.gif", "d");
  }

  private static ItemRow row(String id) {
    return new ItemRow(
        id,
        "P-1",
        "FISH",
        "Name",
        "d",
        "i.gif",
        "A",
        null,
        null,
        null,
        null,
        new BigDecimal("1.00"),
        new BigDecimal("0.50"));
  }

  @Test
  void asksForOneRowMoreThanTheCountToSeeIfThereIsAnotherPage() {
    when(repository.categories(eq("en_US"), any())).thenReturn(List.of());

    service.categories(Locale.US, 3, 2);

    ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
    verify(repository).categories(eq("en_US"), page.capture());
    assertThat(page.getValue().getOffset()).isEqualTo(3);
    assertThat(page.getValue().getPageSize()).isEqualTo(3);
  }

  @Test
  void anExtraRowMeansThereIsANextPageAndIsNotReturned() {
    when(repository.categories(eq("en_US"), any()))
        .thenReturn(List.of(category("A"), category("B"), category("C")));

    Page<CategoryView> page = service.categories(Locale.US, 0, 2);

    assertThat(page.items()).extracting(CategoryView::id).containsExactly("A", "B");
    assertThat(page.hasNext()).isTrue();
    assertThat(page.start()).isZero();
  }

  @Test
  void aFullPageWithNothingAfterItHasNoNext() {
    when(repository.categories(eq("ja_JP"), any()))
        .thenReturn(List.of(category("A"), category("B")));

    Page<CategoryView> page = service.categories(Locale.JAPAN, 0, 2);

    assertThat(page.items()).hasSize(2);
    assertThat(page.hasNext()).isFalse();
  }

  @Test
  void productsOfAnUnknownCategoryAreNotFound() {
    when(repository.products(eq("NOSUCH"), eq("en_US"), any())).thenReturn(List.of());
    when(repository.categoryExists("NOSUCH", "en_US")).thenReturn(false);

    assertThatThrownBy(() -> service.products("NOSUCH", Locale.US, 0, 2))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  void aPageBeyondTheEndOfAKnownCategoryIsEmptyNotMissing() {
    when(repository.products(eq("FISH"), eq("en_US"), any())).thenReturn(List.of());
    when(repository.categoryExists("FISH", "en_US")).thenReturn(true);

    Page<ProductView> page = service.products("FISH", Locale.US, 40, 2);

    assertThat(page.items()).isEmpty();
    assertThat(page.hasNext()).isFalse();
  }

  @Test
  void aNonEmptyPageDoesNotCheckTheParent() {
    when(repository.products(eq("FISH"), eq("en_US"), any())).thenReturn(List.of(product("P")));

    service.products("FISH", Locale.US, 0, 2);

    verify(repository, never()).categoryExists(any(), any());
  }

  @Test
  void itemsOfAProductMissingInTheLocaleAreNotFound() {
    when(repository.items(eq("FL-DSH-01"), eq("ja_JP"), any())).thenReturn(List.of());
    when(repository.productExists("FL-DSH-01", "ja_JP")).thenReturn(false);

    assertThatThrownBy(() -> service.items("FL-DSH-01", Locale.JAPAN, 0, 2))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  void itemsAreMappedToViews() {
    when(repository.items(eq("P-1"), eq("en_US"), any())).thenReturn(List.of(row("EST-1")));

    Page<ItemView> page = service.items("P-1", Locale.US, 0, 2);

    assertThat(page.items()).extracting(ItemView::itemId).containsExactly("EST-1");
    assertThat(page.items().get(0).listPrice().currency()).hasToString("USD");
  }

  @Test
  void anItemWithNoRowInTheLocaleIsNotFound() {
    when(repository.item("EST-15", "ja_JP")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.item("EST-15", Locale.JAPAN))
        .isInstanceOf(NotFoundException.class)
        .hasMessageContaining("EST-15");
  }

  @Test
  void anItemIsMappedToAView() {
    when(repository.item("EST-1", "zh_CN")).thenReturn(Optional.of(row("EST-1")));

    ItemView view = service.item("EST-1", Locale.SIMPLIFIED_CHINESE);

    assertThat(view.itemId()).isEqualTo("EST-1");
    assertThat(view.listPrice().currency()).hasToString("CNY");
  }

  @Test
  void searchPassesTheParsedKeywords() {
    when(repository.search(any(), eq("en_US"), any())).thenReturn(List.of(row("EST-4")));

    Page<ItemView> page = service.search("KOI  tiger", Locale.US, 0, 2);

    verify(repository).search(eq(List.of("koi", "tiger")), eq("en_US"), any());
    assertThat(page.items()).hasSize(1);
  }

  @Test
  void aBlankSearchReturnsAnEmptyPageWithoutAQuery() {
    Page<ItemView> page = service.search("   ", Locale.US, 4, 2);

    assertThat(page.items()).isEmpty();
    assertThat(page.hasNext()).isFalse();
    assertThat(page.start()).isEqualTo(4);
    verifyNoInteractions(repository);
  }

  @Test
  void searchTrimsTheExtraRow() {
    when(repository.search(any(), eq("en_US"), any()))
        .thenReturn(List.of(row("EST-1"), row("EST-2"), row("EST-3")));

    Page<ItemView> page = service.search("%", Locale.US, 0, 2);

    assertThat(page.items()).hasSize(2);
    assertThat(page.hasNext()).isTrue();
  }

  @Test
  void rejectsAnInvalidStartOrCount() {
    assertThatThrownBy(() -> service.categories(Locale.US, -1, 2))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.categories(Locale.US, 0, 0))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
