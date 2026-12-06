package com.example.petstore.contract.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.catalog.CatalogService;
import com.example.petstore.contract.support.FixedTestBeans;
import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-72: an unexpected error shows the localized {@code general_error.screen} with a generic
 * message and a correlation ID (HTTP 500), never the exception message or stack trace.
 *
 * <p>Legacy: {@code P/docroot/general_error.jsp:51-75} printed the exception message; {@code
 * P/docroot/WEB-INF/mappings.xml:110}, {@code MainServlet.java:117-128} (AUD-11, AUD-51). Deviation
 * (ADR-0015). Failure seam (design-spec §13): {@code CatalogService.categories} throws {@code
 * IllegalStateException} while rendering {@code main.screen}. Texts: {@code
 * contract/text/<locale>.tsv} keys {@code general_error.*} ({@code P/docroot/general_error.jsp},
 * {@code ja/}, {@code zh/}); correlation ID: {@link FixedTestBeans#CORRELATION_ID}.
 */
@Tag("catalog")
@Tag("deviation")
@MockitoSpyBean(types = CatalogService.class)
class GeneralErrorContractTest extends CatalogContract {

  private static final String SECRET = "secret-detail-4711";

  private final CatalogService catalog;

  GeneralErrorContractTest(MockMvc mvc, CatalogService catalog) {
    super(mvc);
    this.catalog = catalog;
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-72][ADR-0015] an unexpected error shows the localized general error page")
  @CsvSource({"en_US", "ja_JP", "zh_CN"})
  void unexpectedErrorShowsGeneralError(String locale) throws Exception {
    var session = sessionIn(locale);
    doThrow(new IllegalStateException(SECRET)).when(catalog).categories(any(), anyInt(), anyInt());

    String html = page(get("/main.screen").session(session), status().isInternalServerError());
    String text = Pages.text(html);

    assertThat(text)
        .contains(LegacyText.get(locale, "general_error.title"))
        .contains(LegacyText.get(locale, "general_error.heading"))
        .contains(LegacyText.get(locale, "general_error.message"))
        .contains(LegacyText.get(locale, "general_error.notify"))
        .contains(FixedTestBeans.CORRELATION_ID);
    assertThat(html)
        .doesNotContain(SECRET)
        .doesNotContain("IllegalStateException")
        .doesNotContain("java.lang.")
        .doesNotContain("at com.example");
  }
}
