package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.catalog.ItemView;
import com.example.petstore.shared.Money;
import java.math.BigDecimal;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/** Item mapping (NFR-21, AUD-49: category and product IDs are not swapped). */
class ItemMapperTests {

  private static ItemRow row(String a1, String a2, String a3, String a4, String a5) {
    return new ItemRow(
        "EST-1",
        "FI-SW-01",
        "FISH",
        "Angelfish",
        "Fresh Water fish from Japan",
        "fish3.gif",
        a1,
        a2,
        a3,
        a4,
        a5,
        new BigDecimal("16.50"),
        new BigDecimal("10.00"));
  }

  @Test
  void mapsEveryFieldToItsOwnPlace() {
    ItemView view = ItemMapper.toView(row("Large", null, null, null, null), Locale.US);

    assertThat(view.itemId()).isEqualTo("EST-1");
    assertThat(view.productId()).isEqualTo("FI-SW-01");
    assertThat(view.categoryId()).isEqualTo("FISH");
    assertThat(view.productName()).isEqualTo("Angelfish");
    assertThat(view.description()).isEqualTo("Fresh Water fish from Japan");
    assertThat(view.image()).isEqualTo("fish3.gif");
  }

  @Test
  void keepsTheNonNullAttributesInOrder() {
    ItemView view = ItemMapper.toView(row("Large", "Cuddly", null, "Old", null), Locale.US);

    assertThat(view.attributes()).containsExactly("Large", "Cuddly", "Old");
  }

  @Test
  void anItemWithoutAttributesHasAnEmptyList() {
    assertThat(ItemMapper.toView(row(null, null, null, null, null), Locale.US).attributes())
        .isEmpty();
  }

  @Test
  void pricesAreInTheCurrencyOfTheLocale() {
    assertThat(ItemMapper.toView(row(null, null, null, null, null), Locale.US).listPrice())
        .isEqualTo(Money.of("16.50", "USD"));
    assertThat(
            ItemMapper.toView(row(null, null, null, null, null), Locale.JAPAN)
                .unitCost()
                .currency())
        .hasToString("JPY");
    assertThat(
            ItemMapper.toView(row(null, null, null, null, null), Locale.SIMPLIFIED_CHINESE)
                .listPrice()
                .currency())
        .hasToString("CNY");
  }

  @Test
  void aYenAmountIsScaledToWholeUnits() {
    ItemRow yen =
        new ItemRow(
            "EST-1",
            "P",
            "C",
            "n",
            "d",
            "i",
            null,
            null,
            null,
            null,
            null,
            new BigDecimal("1951.00"),
            new BigDecimal("1551.00"));

    assertThat(ItemMapper.toView(yen, Locale.JAPAN).listPrice().amount().toPlainString())
        .isEqualTo("1951");
  }
}
