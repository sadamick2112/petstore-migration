package com.example.petstore.contract.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.contract.support.Prices;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Locale selection and localized catalog data (FR-10, FR-14, FR-17).
 *
 * <p>Legacy: default and supported locales {@code P/docroot/WEB-INF/web.xml:91-117}, {@code
 * MainServlet.java:110-113}; per-request {@code locale} parameter {@code
 * TemplateServlet.java:157-166} (AUD-63 rules 1, 3, 4). Catalog rows per locale: {@code
 * P/docroot/populate/Populate-UTF8.xml} (lines cited). Screen titles: {@code contract/text/*.tsv}
 * key {@code main.title} ({@code screendefinitions_<locale>.xml:46}).
 */
@Tag("catalog")
@Tag("parity")
class LocaleContractTest extends CatalogContract {

  LocaleContractTest(MockMvc mvc) {
    super(mvc);
  }

  private String mainText(MockHttpSession session) throws Exception {
    return Pages.text(page(get("/main.screen").session(session)));
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-10] EST-1 shows the current locale's name, description and prices")
  @CsvSource(
      delimiter = '|',
      value = {
        // :280 Angelfish, :559 description, :554 list 16.50, :555 unit cost 10.00
        "en_US | Angelfish | Fresh Water fish from Japan | 16.50 | 10.00 | USD",
        // :285, :567, :562 list 1951, :563 unit cost 1551
        "ja_JP | エンゼルフィッシュ | 日本産の淡水魚 | 1951 | 1551 | JPY",
        // :290, :575, :570 list 142, :571 unit cost 86
        "zh_CN | 天使鱼 | 日本产的淡水鱼 | 142 | 86 | CNY"
      })
  void itemIsLocalized(
      String locale, String name, String description, String list, String cost, String currency)
      throws Exception {
    String html = page(get("/item.screen?item_id={id}", "EST-1").session(sessionIn(locale)));

    assertThat(Pages.text(html)).contains(name, description);
    // FR-10: asserted by amount and currency code; item.jsp:66-69 list price, then your price.
    assertThat(money(Prices.in(html)))
        .containsExactly(money(list, currency), money(cost, currency));
  }

  @Test
  @DisplayName("[FR-14] a new session is in en_US")
  void defaultsToEnUs() throws Exception {
    assertThat(mainText(new MockHttpSession())).contains(LegacyText.get("en_US", "main.title"));
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-14] ja_JP and zh_CN are supported")
  @CsvSource({"ja_JP", "zh_CN"})
  void supportsJaAndZh(String locale) throws Exception {
    assertThat(mainText(sessionIn(locale))).contains(LegacyText.get(locale, "main.title"));
  }

  @Test
  @DisplayName("[FR-14] an unknown locale falls back to en_US")
  void unknownLocaleFallsBack() throws Exception {
    MockHttpSession session = sessionIn("ja_JP");
    mvc.perform(get("/changelocale.do?locale={l}", "fr_FR").session(session));

    assertThat(mainText(session))
        .contains(LegacyText.get("en_US", "main.title"))
        .doesNotContain(LegacyText.get("ja_JP", "main.title"));
  }

  @Test
  @DisplayName("[FR-17] a locale parameter changes the locale for that request only")
  void localeParameterIsPerRequest() throws Exception {
    MockHttpSession session = new MockHttpSession();

    String once = Pages.text(page(get("/main.screen").param("locale", "ja_JP").session(session)));
    assertThat(once).contains(LegacyText.get("ja_JP", "main.title"));

    assertThat(mainText(session))
        .contains(LegacyText.get("en_US", "main.title"))
        .doesNotContain(LegacyText.get("ja_JP", "main.title"));
  }

  @Test
  @DisplayName("[FR-17] a locale parameter leaves the session locale unchanged")
  void localeParameterKeepsTheSessionLocale() throws Exception {
    MockHttpSession session = sessionIn("ja_JP");

    String once = Pages.text(page(get("/main.screen").param("locale", "zh_CN").session(session)));
    assertThat(once).contains(LegacyText.get("zh_CN", "main.title"));

    assertThat(mainText(session)).contains(LegacyText.get("ja_JP", "main.title"));
  }
}
