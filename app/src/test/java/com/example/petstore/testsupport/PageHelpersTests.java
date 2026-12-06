package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.contract.support.Pages.Form;
import com.example.petstore.contract.support.Pages.Link;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Unit tests for the legacy text tables and the page readers (T-CT-BASE addendum). */
class PageHelpersTests {

  @Test
  void readsALegacyTextByLocaleAndKey() {
    // contract/text/ja_JP.tsv row banner.cart_link (P/docroot/ja/banner.jsp:63).
    assertThat(LegacyText.get("ja_JP", "banner.cart_link")).isEqualTo("カート");
    assertThat(LegacyText.get("en_US", "main.title"))
        .isEqualTo("Welcome to the BluePrints Petstore");
  }

  @Test
  void failsOnAnUnknownKeyOrLocale() {
    assertThatThrownBy(() -> LegacyText.get("en_US", "no.such.key"))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("no.such.key");
    assertThatThrownBy(() -> LegacyText.get("fr_FR", "main.title"))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("fr_FR");
  }

  @Test
  void listsTheTextsOfOneScreenInTableOrder() {
    assertThat(LegacyText.screen("en_US", "item"))
        .containsExactly(
            Map.entry("item.title", "Item"),
            Map.entry("item.list_price", "List Price:"),
            Map.entry("item.your_price", "Your Price:"),
            Map.entry("item.add_to_cart", "Add to Cart"));
  }

  @Test
  void textDecodesReferencesAndCollapsesWhitespace() {
    assertThat(Pages.text("<p>Use the &#39;Back&#39;\n   button &amp; go</p>"))
        .isEqualTo("<p>Use the 'Back' button & go</p>");
  }

  @Test
  void readsLinksToAPathWithTheirDecodedParameters() {
    String html =
        "<a href=\"/petstore/category.screen?category_id=FISH&amp;start=2&amp;count=2\">Next</a>"
            + "<a href='/petstore/item.screen?item_id=EST-1'>x</a>"
            + "<a href=\"/petstore/search.screen?keywords=koi+%3Cb%3E\">y</a>";

    assertThat(Pages.links(html, "category.screen"))
        .containsExactly(
            new Link(
                "/petstore/category.screen",
                Map.of("category_id", "FISH", "start", "2", "count", "2")));
    assertThat(Pages.links(html, "search.screen").get(0).params())
        .containsEntry("keywords", "koi <b>");
    assertThat(Pages.links(html, "product.screen")).isEmpty();
  }

  @Test
  void readsFormsWithActionQueryAndNamedFields() {
    String html =
        """
        <form method="POST" action="/petstore/cart.do?action=purchase">
          <input type="hidden" name="itemId" value="EST-1"/>
          <input type="hidden" name="_csrf" value="t"/>
          <button type="submit">Add to Cart</button>
        </form>
        <form action="/petstore/search.screen"><input name="keywords"></form>
        """;

    assertThat(Pages.forms(html))
        .containsExactly(
            new Form(
                "post",
                "/petstore/cart.do",
                Map.of("action", "purchase", "itemId", "EST-1", "_csrf", "t")),
            new Form("get", "/petstore/search.screen", Map.of("keywords", "")));
  }
}
