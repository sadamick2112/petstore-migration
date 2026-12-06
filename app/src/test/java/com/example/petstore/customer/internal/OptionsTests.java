package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Option lists and the stored-value rule (FR-48, ADR-0016 addendum). */
class OptionsTests {

  private static List<String> values(List<Options.Option> options) {
    return options.stream().map(Options.Option::value).toList();
  }

  @Test
  void cardTypesAreTheSharedList() {
    assertThat(values(Options.cardTypes(null)))
        .containsExactly("Java(TM) Card", "Duke Express", "Meow Card");
  }

  @Test
  void monthsAreOneToTwelveAndYearsAreTheUnion() {
    assertThat(values(Options.months(null)))
        .containsExactly("01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12");
    assertThat(values(Options.years(null))).containsExactly("2001", "2002", "2003", "2004", "2005");
  }

  @Test
  void aStoredValueOutsideTheListIsAddedAndSelected() {
    List<Options.Option> options = Options.cardTypes("VISA");

    assertThat(values(options))
        .containsExactly("Java(TM) Card", "Duke Express", "Meow Card", "VISA");
    assertThat(options)
        .filteredOn(Options.Option::selected)
        .extracting(Options.Option::value)
        .containsExactly("VISA");
  }

  @Test
  void aStoredValueInTheListIsSelectedAndNotRepeated() {
    List<Options.Option> options = Options.years("2004");

    assertThat(values(options)).hasSize(5);
    assertThat(options)
        .filteredOn(Options.Option::selected)
        .extracting(Options.Option::value)
        .containsExactly("2004");
  }

  @Test
  void withNoCurrentValueNothingIsSelected() {
    assertThat(Options.months("")).noneMatch(Options.Option::selected);
    assertThat(Options.months(null)).noneMatch(Options.Option::selected);
  }

  @Test
  void statesCarryTheScreensBundleKeysAndAStoredStateHasNone() {
    List<Options.Option> options = Options.states("create_customer", "CA");

    assertThat(options)
        .extracting(Options.Option::value, Options.Option::labelKey)
        .containsExactly(
            org.assertj.core.api.Assertions.tuple("California", "create_customer.state.california"),
            org.assertj.core.api.Assertions.tuple("New York", "create_customer.state.new_york"),
            org.assertj.core.api.Assertions.tuple("Texas", "create_customer.state.texas"),
            org.assertj.core.api.Assertions.tuple("CA", null));
    assertThat(options.get(3).selected()).isTrue();
  }

  @Test
  void countriesLanguagesAndCategoriesUseTheirKeys() {
    assertThat(Options.countries("update_customer", "USA"))
        .extracting(Options.Option::labelKey)
        .containsExactly(
            "update_customer.country.usa",
            "update_customer.country.canada",
            "update_customer.country.japan",
            "update_customer.country.china");
    assertThat(Options.languages("customer", "ja_JP"))
        .extracting(Options.Option::value, Options.Option::labelKey, Options.Option::selected)
        .contains(
            org.assertj.core.api.Assertions.tuple("ja_JP", "customer.language.japanese", true));
    assertThat(Options.categories("customer", "FISH"))
        .extracting(Options.Option::value)
        .containsExactly("BIRDS", "CATS", "DOGS", "FISH", "REPTILES");
  }

  @Test
  void validValueSetsMatchTheLists() {
    assertThat(Options.CARD_TYPES).containsExactly("Java(TM) Card", "Duke Express", "Meow Card");
    assertThat(Options.LANGUAGES).containsExactly("en_US", "ja_JP", "zh_CN");
    assertThat(Options.CATEGORIES).containsExactly("BIRDS", "CATS", "DOGS", "FISH", "REPTILES");
    assertThat(Options.STATES).containsExactly("California", "New York", "Texas");
    assertThat(Options.COUNTRIES).containsExactly("USA", "Canada", "Japan", "China");
  }
}
