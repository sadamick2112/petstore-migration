package com.example.petstore.contract.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-69: user-entered and database values are HTML-escaped on every screen.
 *
 * <p>Legacy: {@code P/docroot/search.jsp:89} echoes the keywords with {@code <c:out>}, which
 * escapes XML by default ({@code LS/lib/jstl/c.tld:82-104}, {@code escapeXml} default true). The
 * search must have results for the keywords to be echoed (search.jsp:76-89), hence "koi" (Koi,
 * {@code Populate-UTF8.xml:314}).
 */
@Tag("catalog")
@Tag("parity")
class EscapingContractTest extends CatalogContract {

  EscapingContractTest(MockMvc mvc) {
    super(mvc);
  }

  @Test
  @DisplayName("[FR-69] search keywords are echoed as text, not markup")
  void keywordsAreEscaped() throws Exception {
    String html = page(get("/search.screen").param("keywords", "koi <b>x</b>"));

    assertThat(itemIds(html)).containsExactlyInAnyOrder("EST-4", "EST-5");
    assertThat(html).contains("&lt;b&gt;x&lt;/b&gt;").doesNotContain("<b>x</b>");
  }

  @Test
  @DisplayName("[FR-69] a script in the keywords is never rendered as a script")
  void scriptIsEscaped() throws Exception {
    String html = page(get("/search.screen").param("keywords", "koi <script>alert(1)</script>"));

    assertThat(html).contains("&lt;script&gt;").doesNotContain("<script>alert(1)");
  }
}
