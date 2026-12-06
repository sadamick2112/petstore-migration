package com.example.petstore.contract.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.FixedTestBeans;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-75 [catalog, search]: the JSON API under {@code /api/v1} exposes catalog browse and search
 * through the same services, with money as amount plus currency code and JSON errors with a
 * correlation ID and no trace.
 *
 * <p>Legacy had HTML servlets only ({@code P/docroot/WEB-INF/web.xml:91-158}). Deviation
 * (ADR-0004); contract: design-spec §4 (Page, Item, Money, Error). Expected values come from {@code
 * P/docroot/populate/Populate-UTF8.xml} (lines cited) and the legacy SQL ordering ({@code
 * CatalogDAOSQL.xml:71-91} "order by name").
 */
@Tag("catalog")
@Tag("deviation")
class CatalogApiContractTest extends CatalogContract {

  CatalogApiContractTest(MockMvc mvc) {
    super(mvc);
  }

  private DocumentContext json(MockHttpServletRequestBuilder request, ResultMatcher expected)
      throws Exception {
    String body =
        mvc.perform(request.accept(MediaType.APPLICATION_JSON))
            .andExpect(expected)
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    return JsonPath.parse(body);
  }

  private DocumentContext json(MockHttpServletRequestBuilder request) throws Exception {
    return json(request, status().isOk());
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] lists the categories ordered by name")
  void listsCategories() throws Exception {
    // en names Populate-UTF8.xml:208,222,236,250,264 by name: Birds, Cats, Dogs, Fish, Reptiles.
    DocumentContext page =
        json(get("/api/v1/categories").param("locale", "en_US").param("count", "5"));

    List<String> ids = page.read("$.items[*].id");
    assertThat(ids).containsExactly("BIRDS", "CATS", "DOGS", "FISH", "REPTILES");
    assertThat(page.read("$.hasNext", Boolean.class)).isFalse();
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] pages a category's products by name, two by default")
  void pagesProducts() throws Exception {
    // FISH by name: Angelfish FI-SW-01 (:280), Goldfish FI-FW-02 (:331), Koi, Tiger Shark.
    DocumentContext page =
        json(get("/api/v1/categories/{id}/products", "FISH").param("locale", "en_US"));

    List<String> ids = page.read("$.items[*].id");
    assertThat(ids).containsExactly("FI-SW-01", "FI-FW-02");
    assertThat(page.read("$.start", Integer.class)).isZero();
    assertThat(page.read("$.hasNext", Boolean.class)).isTrue();
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] lists a product's items")
  void listsItems() throws Exception {
    // FI-SW-01: EST-1 (:552), EST-2 (:578).
    DocumentContext page =
        json(get("/api/v1/products/{id}/items", "FI-SW-01").param("locale", "en_US"));

    List<String> ids = page.read("$.items[*].itemId");
    assertThat(ids).containsExactlyInAnyOrder("EST-1", "EST-2");
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] returns an item with money as amount and currency code")
  void returnsAnItem() throws Exception {
    // EST-1 ja_JP: list 1951 (:562), unit cost 1551 (:563), 日本産の淡水魚 (:567), fish3.gif (:566).
    DocumentContext item = json(get("/api/v1/items/{id}", "EST-1").param("locale", "ja_JP"));

    assertThat(item.read("$.itemId", String.class)).isEqualTo("EST-1");
    assertThat(item.read("$.productId", String.class)).isEqualTo("FI-SW-01");
    assertThat(item.read("$.categoryId", String.class)).isEqualTo("FISH");
    assertThat(item.read("$.description", String.class)).isEqualTo("日本産の淡水魚");
    assertThat(item.read("$.image", String.class)).endsWith("fish3.gif");
    assertThat(
            money(item.read("$.listPrice.amount", String.class), item.read("$.listPrice.currency")))
        .isEqualTo(money("1951", "JPY"));
    assertThat(
            money(item.read("$.unitCost.amount", String.class), item.read("$.unitCost.currency")))
        .isEqualTo(money("1551", "JPY"));
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] an item not in the locale is a JSON 404 with a correlation ID")
  void itemNotInLocaleIs404() throws Exception {
    // EST-15 has no ja-JP row (Populate-UTF8.xml:882-897).
    String body =
        mvc.perform(
                get("/api/v1/items/{id}", "EST-15")
                    .param("locale", "ja_JP")
                    .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound())
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    DocumentContext error = JsonPath.parse(body);

    assertThat(error.read("$.status", Integer.class)).isEqualTo(404);
    assertThat(error.read("$.correlationId", String.class))
        .isEqualTo(FixedTestBeans.CORRELATION_ID);
    assertThat(body).doesNotContain("trace").doesNotContain("Exception");
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] searches case-insensitively with unit cost in the results")
  void searches() throws Exception {
    // Koi (:314): EST-4, EST-5, unit cost 12.00 (:630, :653).
    DocumentContext page =
        json(
            get("/api/v1/search")
                .param("keywords", "KOI")
                .param("locale", "en_US")
                .param("count", "50"));

    List<String> ids = page.read("$.items[*].itemId");
    assertThat(ids).containsExactlyInAnyOrder("EST-4", "EST-5");
    List<String> costs = page.read("$.items[*].unitCost.amount");
    assertThat(costs).allSatisfy(c -> assertThat(money(c, "USD")).isEqualTo(money("12.00", "USD")));
  }
}
