package com.example.petstore.contract.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.ContractTestBase;
import java.net.URI;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-16: after {@code changelocale.do} the user returns to the referring screen if it is a known
 * screen of this app, otherwise to {@code main.screen}; no client-supplied state is deserialized.
 *
 * <p>Legacy: {@code P/docroot/WEB-INF/mappings.xml:99-102} maps {@code changelocale.do} to {@code
 * ClientStateFlowHandler}, which forwarded to the referring screen with the page's re-posted
 * parameters ({@code ClientStateTag.java:123-160}, {@code ClientStateFlowHandler.java:70-101}) and
 * Java-deserialized client fields (AUD-12). Deviation (ADR-0018 + addendum "FR-16 return keeps the
 * query string"): a redirect to the {@code Referer} path and query if that path is a known screen
 * (design-spec §2 {@code ScreenPaths}, §3 "Locale change").
 */
@Tag("shared")
@Tag("deviation")
class LocaleReturnContractTest extends ContractTestBase {

  // MockMvc's default server is http://localhost:80, so this is the app's own origin.
  private static final String ORIGIN = "http://localhost";

  LocaleReturnContractTest(MockMvc mvc) {
    super(mvc);
  }

  private URI redirectOf(MockHttpServletRequestBuilder request) throws Exception {
    String location =
        mvc.perform(request)
            .andExpect(status().isFound())
            .andReturn()
            .getResponse()
            .getHeader(HttpHeaders.LOCATION);
    assertThat(location).isNotNull();
    return URI.create(location);
  }

  private static MockHttpServletRequestBuilder changeLocale(String locale, String referer) {
    MockHttpServletRequestBuilder request = get("/changelocale.do?locale={locale}", locale);
    return referer == null ? request : request.header(HttpHeaders.REFERER, referer);
  }

  @Test
  @DisplayName("[FR-16][ADR-0018] returns to the referring known screen")
  void returnsToTheReferringKnownScreen() throws Exception {
    // design-spec §2: cart.screen is a known *.screen path; mappings.xml:99-102 (flow returns).
    URI target = redirectOf(changeLocale("ja_JP", ORIGIN + "/petstore/cart.screen"));

    assertThat(target.getPath()).isEqualTo("/petstore/cart.screen");
    assertThat(target.getRawQuery()).isNull();
  }

  @Test
  @DisplayName("[FR-16][ADR-0018] keeps the referring screen's query string")
  void keepsTheReferringScreensQueryString() throws Exception {
    // ClientStateTag.java:123-160 re-posted the page's parameters; ADR-0018 addendum: the query is
    // kept. The URL is a legacy link: P/docroot/main.jsp:48 (category FISH:
    // P/docroot/populate/Populate-UTF8.xml:206).
    URI target =
        redirectOf(changeLocale("zh_CN", ORIGIN + "/petstore/category.screen?category_id=FISH"));

    assertThat(target.getPath()).isEqualTo("/petstore/category.screen");
    assertThat(target.getRawQuery()).isEqualTo("category_id=FISH");
  }

  @Test
  @DisplayName("[FR-16][ADR-0018] goes to main.screen without a Referer")
  void goesToMainWithoutAReferer() throws Exception {
    // design-spec §2: "302 → referring known screen, else main.screen".
    URI target = redirectOf(changeLocale("ja_JP", null));

    assertThat(target.getPath()).isEqualTo("/petstore/main.screen");
    assertThat(target.getRawQuery()).isNull();
  }

  @Test
  @DisplayName("[FR-16][ADR-0018] goes to main.screen when the referring screen is unknown")
  void goesToMainForAnUnknownScreen() throws Exception {
    URI target = redirectOf(changeLocale("ja_JP", ORIGIN + "/petstore/no_such_page.screen?x=1"));

    assertThat(target.getPath()).isEqualTo("/petstore/main.screen");
    assertThat(target.getRawQuery()).isNull();
  }

  @Test
  @DisplayName("[FR-16][ADR-0018] goes to main.screen when the Referer is an action, not a screen")
  void goesToMainForAnAction() throws Exception {
    // design-spec §2: ScreenPaths holds the *.screen paths only; cart.do is an action.
    URI target = redirectOf(changeLocale("en_US", ORIGIN + "/petstore/cart.do"));

    assertThat(target.getPath()).isEqualTo("/petstore/main.screen");
  }

  @Test
  @DisplayName("[FR-16][ADR-0018] goes to main.screen when the Referer is outside this context")
  void goesToMainForAnotherContext() throws Exception {
    // design-spec §3: a known screen "with the same context" only.
    URI target = redirectOf(changeLocale("ja_JP", ORIGIN + "/other/cart.screen"));

    assertThat(target.getPath()).isEqualTo("/petstore/main.screen");
  }

  @Test
  @DisplayName("[FR-16][ADR-0018] goes to main.screen when the Referer is another site")
  void goesToMainForAnotherSite() throws Exception {
    URI target = redirectOf(changeLocale("ja_JP", "http://attacker.example/phish"));

    assertThat(target.getHost()).isIn(null, "localhost");
    assertThat(target.getPath()).isEqualTo("/petstore/main.screen");
  }

  @Test
  @DisplayName("[FR-16][ADR-0018] ignores legacy client-state fields")
  void ignoresLegacyClientStateFields() throws Exception {
    // ClientStateFlowHandler.java:70-101 decoded and deserialized every <cacheId>_attribute_<key>
    // field (AUD-12). They must have no effect: the request behaves as without them.
    URI target =
        redirectOf(
            changeLocale("ja_JP", ORIGIN + "/petstore/cart.screen")
                .param("cacheId", "petstore")
                .param("petstore_attribute_item", "rO0ABXNyABFqYXZhLnV0aWwuSGFzaE1hcA=="));

    assertThat(target.getPath()).isEqualTo("/petstore/cart.screen");
    assertThat(target.getRawQuery()).isNull();
  }
}
