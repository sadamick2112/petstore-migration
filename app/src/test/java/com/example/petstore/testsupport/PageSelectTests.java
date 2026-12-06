package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.contract.support.Pages;
import org.junit.jupiter.api.Test;

/** Unit tests for reading select options and the selected value (T-CT-BASE addendum). */
class PageSelectTests {

  private static final String HTML =
      """
      <select name="credit_card_type">
        <option value="Java(TM) Card">Java(TM) Card</option>
        <option value="Duke Express">Duke Express</option>
        <option value="VISA" selected="selected">VISA</option>
      </select>
      <SELECT name='credit_card_expiry_year'><option value=2001>2001<option selected value=04>04
      </SELECT>
      <select name="language"><option value="en_US">English</option></select>
      """;

  @Test
  void listsOptionValuesInOrder() {
    assertThat(Pages.options(HTML, "credit_card_type"))
        .containsExactly("Java(TM) Card", "Duke Express", "VISA");
    assertThat(Pages.options(HTML, "credit_card_expiry_year")).containsExactly("2001", "04");
    assertThat(Pages.options(HTML, "missing")).isEmpty();
  }

  @Test
  void readsTheSelectedValue() {
    assertThat(Pages.selected(HTML, "credit_card_type")).contains("VISA");
    assertThat(Pages.selected(HTML, "credit_card_expiry_year")).contains("04");
    assertThat(Pages.selected(HTML, "language")).isEmpty();
    assertThat(Pages.selected(HTML, "missing")).isEmpty();
  }
}
