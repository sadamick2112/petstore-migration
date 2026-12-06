package com.example.petstore.cart.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.petstore.cart.CartLine;
import com.example.petstore.cart.CartView;
import com.example.petstore.catalog.CatalogService;
import com.example.petstore.catalog.ItemView;
import com.example.petstore.shared.CurrentLocale;
import com.example.petstore.shared.Money;
import com.example.petstore.shared.NotFoundException;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DefaultCartServiceTests {

  private static final Locale EN = Locale.of("en", "US");
  private static final Locale JA = Locale.of("ja", "JP");

  private final CatalogService catalog = mock(CatalogService.class);
  private final CurrentLocale currentLocale = mock(CurrentLocale.class);
  private final Cart cart = new Cart();
  private final DefaultCartService service = new DefaultCartService(cart, catalog, currentLocale);

  private static ItemView item(String id, String name, String price, String currency) {
    Money money = Money.of(price, currency);
    return new ItemView(id, "P", "C", name, "desc", "img", List.of("attr"), money, money);
  }

  @BeforeEach
  void english() {
    when(currentLocale.get()).thenReturn(EN);
    when(catalog.item("EST-1", EN)).thenReturn(item("EST-1", "Tail", "16.50", "USD"));
    when(catalog.item("EST-4", EN)).thenReturn(item("EST-4", "Fur", "18.50", "USD"));
    when(catalog.item("EST-1", JA)).thenReturn(item("EST-1", "Tail-ja", "1951", "JPY"));
    when(catalog.item("EST-15", EN)).thenReturn(item("EST-15", "Manx", "23.50", "USD"));
    when(catalog.item(eq("EST-15"), eq(JA))).thenThrow(new NotFoundException("EST-15"));
    when(catalog.item(eq("EST-999"), any())).thenThrow(new NotFoundException("EST-999"));
  }

  @Test
  void addChecksTheCatalogInTheCurrentLocale() {
    service.add("EST-1");
    assertThat(cart.quantities()).containsEntry("EST-1", 1);
  }

  @Test
  void addOfAnUnknownItemLeavesTheCartUnchanged() {
    service.add("EST-1");
    assertThatThrownBy(() -> service.add("EST-999")).isInstanceOf(NotFoundException.class);
    assertThat(cart.quantities()).containsOnlyKeys("EST-1");
  }

  @Test
  void addOfAnItemNotInTheLocaleIsNotFound() {
    when(currentLocale.get()).thenReturn(JA);
    assertThatThrownBy(() -> service.add("EST-15")).isInstanceOf(NotFoundException.class);
    assertThat(cart.quantities()).isEmpty();
  }

  @Test
  void viewPricesLinesAtListPriceInInsertionOrder() {
    service.add("EST-4");
    service.add("EST-1");
    service.setQuantity("EST-1", 2);

    CartView view = service.view();

    assertThat(view.lines()).extracting(CartLine::itemId).containsExactly("EST-4", "EST-1");
    assertThat(view.lines()).extracting(CartLine::quantity).containsExactly(1, 2);
    assertThat(view.count()).isEqualTo(2);
    assertThat(view.total()).isEqualTo(Money.of("51.50", "USD"));
    assertThat(view.lines().get(0).unitPrice()).isEqualTo(Money.of("18.50", "USD"));
  }

  @Test
  void viewIsRepricedWhenTheLocaleChanges() {
    service.add("EST-1");
    when(currentLocale.get()).thenReturn(JA);

    CartView view = service.view();

    assertThat(view.lines().get(0).unitPrice()).isEqualTo(Money.of("1951", "JPY"));
    assertThat(view.total()).isEqualTo(Money.of("1951", "JPY"));
  }

  @Test
  void lineMissingInTheLocaleShowsEnglishUnpricedAndIsNotInTheTotal() {
    service.add("EST-1");
    service.add("EST-15");
    when(currentLocale.get()).thenReturn(JA);

    CartView view = service.view();

    CartLine missing = view.lines().get(1);
    assertThat(missing.itemId()).isEqualTo("EST-15");
    assertThat(missing.name()).isEqualTo("Manx");
    assertThat(missing.purchasable()).isFalse();
    assertThat(missing.unitPrice()).isNull();
    assertThat(view.count()).isEqualTo(2);
    assertThat(view.total()).isEqualTo(Money.of("1951", "JPY"));
  }

  @Test
  void aFailedLookupIsNotHidden() {
    service.add("EST-1");
    when(catalog.item("EST-1", EN)).thenThrow(new IllegalStateException("down"));
    assertThatThrownBy(service::view).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void setQuantityRemovesOnZeroAndRejectsAboveTheCap() {
    service.add("EST-1");
    assertThatIllegalArgumentException().isThrownBy(() -> service.setQuantity("EST-1", 1000));
    assertThat(cart.quantities()).containsEntry("EST-1", 1);
    service.setQuantity("EST-1", 0);
    assertThat(cart.quantities()).isEmpty();
  }

  @Test
  void removeAndClear() {
    service.add("EST-1");
    service.add("EST-4");
    service.remove("EST-1");
    assertThat(cart.quantities()).containsOnlyKeys("EST-4");
    service.clear();
    assertThat(service.view().lines()).isEmpty();
    assertThat(service.view().total()).isEqualTo(Money.of("0", "USD"));
  }
}
