package com.example.petstore.contract.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.contract.support.Pages.Form;
import com.example.petstore.contract.support.Pages.Link;
import com.example.petstore.contract.support.Prices;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Browsing the catalog: home, sidebar, category, product and item screens, and image paths
 * (FR-01–05, FR-12). Expected IDs, names and prices come from the legacy seed {@code
 * P/docroot/populate/Populate-UTF8.xml} (line cited per value) and the legacy JSPs.
 */
@Tag("catalog")
@Tag("parity")
class BrowseContractTest extends CatalogContract {

  BrowseContractTest(MockMvc mvc) {
    super(mvc);
  }

  /** The {@code cart.do} purchase form for an item (design-spec §2: POST, action=purchase). */
  private static boolean hasAddToCart(String html, String itemId) {
    return Pages.forms(html).stream()
        .anyMatch((Form f) ->
            f.method().equals("post")
                && f.action().endsWith("/cart.do")
                && "purchase".equals(f.fields().get("action"))
                && itemId.equals(f.fields().get("itemId")));
  }

  @Test
  @DisplayName("[FR-01] main.screen links to the five categories")
  void homeLinksToTheFiveCategories() throws Exception {
    // P/docroot/main.jsp:45-57 (image map areas); ja_JP so the English map labels (main.map.*,
    // contract/text/ja_JP.tsv, P/docroot/main.jsp:45-57) are told apart from the ja sidebar names.
    String html = Pages.text(page(get("/main.screen").session(sessionIn("ja_JP"))));

    assertThat(linked(html, "category.screen", "category_id"))
        .containsExactlyInAnyOrder("FISH", "DOGS", "REPTILES", "CATS", "BIRDS");
    assertThat(html).contains("Birds", "Fish", "Dogs", "Reptiles", "Cats");
  }

  @Test
  @DisplayName("[FR-02] the sidebar lists the five categories ordered by name")
  void sidebarListsTheCategoriesByName() throws Exception {
    // CatalogDAOSQL.xml:71-77 "order by name"; en names Populate-UTF8.xml:208,222,236,250,264
    // (Fish, Dogs, Reptiles, Cats, Birds) sort as Birds, Cats, Dogs, Fish, Reptiles. The item page
    // has no other category links.
    String html = page(get("/item.screen?item_id={id}", "EST-1"));

    assertThat(linked(html, "category.screen", "category_id"))
        .containsExactly("BIRDS", "CATS", "DOGS", "FISH", "REPTILES");
    assertThat(Pages.text(html))
        .contains(LegacyText.get("en_US", "sidebar.heading"))
        .contains("Birds", "Cats", "Dogs", "Fish", "Reptiles");
  }

  @Test
  @DisplayName("[FR-02] the sidebar shows the category names of the current locale")
  void sidebarShowsLocalizedNames() throws Exception {
    // ja names: Populate-UTF8.xml:212 魚, :226 犬, :240 爬虫類, :254 猫, :268 鳥.
    String html = page(get("/item.screen?item_id={id}", "EST-1").session(sessionIn("ja_JP")));

    assertThat(linked(html, "category.screen", "category_id"))
        .containsExactlyInAnyOrder("BIRDS", "CATS", "DOGS", "FISH", "REPTILES");
    assertThat(Pages.text(html)).contains("魚", "犬", "爬虫類", "猫", "鳥");
  }

  @Test
  @DisplayName("[FR-03] category.screen lists the first two products by name with a Next link")
  void categoryFirstPage() throws Exception {
    // category.jsp:66-72 defaults start 0, count 2. FISH products (Populate-UTF8.xml:280
    // Angelfish FI-SW-01, :297 Tiger Shark FI-SW-02, :314 Koi FI-FW-01, :331 Goldfish FI-FW-02)
    // by name: Angelfish, Goldfish | Koi, Tiger Shark.
    String html = page(get("/category.screen?category_id={id}", "FISH"));

    assertThat(productIds(html)).containsExactly("FI-SW-01", "FI-FW-02");
    assertThat(Pages.text(html)).contains("Angelfish", "Goldfish").doesNotContain("Tiger Shark");
    // Page.java getStartOfNextPage = start + size = 2; no Previous on the first page.
    List<Link> paging = pagingLinks(html, "category.screen");
    assertThat(paging).extracting(l -> l.params().get("start")).containsExactly("2");
    assertThat(paging.get(0).params()).containsEntry("category_id", "FISH");
  }

  @Test
  @DisplayName("[FR-03] category.screen second page has a Previous link and no Next")
  void categorySecondPage() throws Exception {
    // Page.java: previous = max(start - size, 0) = 0; hasNext false after the 4th product.
    String html = page(get("/category.screen?category_id={id}&start=2&count=2", "FISH"));

    assertThat(productIds(html)).containsExactly("FI-FW-01", "FI-SW-02");
    assertThat(pagingLinks(html, "category.screen"))
        .extracting(l -> l.params().get("start"))
        .containsExactly("0");
  }

  @Test
  @DisplayName(
      "[FR-04] product.screen lists items with attribute, name, list price and Add to Cart")
  void productListsItems() throws Exception {
    // FI-SW-01 Angelfish (Populate-UTF8.xml:280) has EST-1 (attr1 Large :556, list 16.50 :554) and
    // EST-2 (attr1 Small :582, list 16.50 :580). product.jsp:80-115 shows list price, not cost.
    String html = page(get("/product.screen?product_id={id}", "FI-SW-01"));

    assertThat(itemIds(html)).containsExactlyInAnyOrder("EST-1", "EST-2");
    assertThat(Pages.text(html)).contains("Large", "Small", "Angelfish");
    assertThat(money(Prices.in(html))).containsExactly("16.5 USD", "16.5 USD");
    assertThat(hasAddToCart(html, "EST-1")).isTrue();
    assertThat(hasAddToCart(html, "EST-2")).isTrue();
    assertThat(pagingLinks(html, "product.screen")).isEmpty();
  }

  @Test
  @DisplayName("[FR-04] product.screen pages its items two at a time")
  void productPaging() throws Exception {
    // K9-RT-02 Labrador Retriever (Populate-UTF8.xml:416) has EST-22..EST-25 (:1036-1127).
    // Legacy GET_ITEMS has no ORDER BY (CatalogDAOSQL.xml:102-111), so pages are compared as sets.
    String first = page(get("/product.screen?product_id={id}", "K9-RT-02"));
    String second = page(get("/product.screen?product_id={id}&start=2&count=2", "K9-RT-02"));

    assertThat(itemIds(first)).hasSize(2);
    assertThat(itemIds(second)).hasSize(2).doesNotContainAnyElementsOf(itemIds(first));
    assertThat(union(itemIds(first), itemIds(second)))
        .containsExactlyInAnyOrder("EST-22", "EST-23", "EST-24", "EST-25");
    assertThat(pagingLinks(first, "product.screen"))
        .extracting(l -> l.params().get("start"))
        .containsExactly("2");
    assertThat(pagingLinks(second, "product.screen"))
        .extracting(l -> l.params().get("start"))
        .containsExactly("0");
  }

  @Test
  @DisplayName(
      "[FR-05] item.screen shows image, description, attribute, both prices and Add to Cart")
  void itemShowsDetails() throws Exception {
    // EST-1: list 16.50 (Populate-UTF8.xml:554), unit cost 10.00 (:555), attr1 Large (:556),
    // image fish3.gif (:558), description "Fresh Water fish from Japan" (:559).
    // item.jsp:62-77: List Price then Your Price.
    String html = page(get("/item.screen?item_id={id}", "EST-1"));

    assertThat(Pages.text(html))
        .contains("Fresh Water fish from Japan", "Large")
        .contains(LegacyText.get("en_US", "item.list_price"))
        .contains(LegacyText.get("en_US", "item.your_price"));
    assertThat(money(Prices.in(html))).containsExactly("16.5 USD", "10 USD");
    assertThat(hasImage(html, "fish3.gif")).isTrue();
    assertThat(hasAddToCart(html, "EST-1")).isTrue();
  }

  @Test
  @DisplayName("[FR-12] item pages reference images by their legacy paths")
  void itemImagesUseLegacyPaths() throws Exception {
    // Populate-UTF8.xml:558 EST-1 fish3.gif, :793 EST-11 lizard3.gif, :949 EST-18 bird4.gif.
    Map<String, String> images =
        Map.of("EST-1", "fish3.gif", "EST-11", "lizard3.gif", "EST-18", "bird4.gif");
    MockHttpSession session = new MockHttpSession();
    for (Map.Entry<String, String> e : images.entrySet()) {
      String html = page(get("/item.screen?item_id={id}", e.getKey()).session(session));
      assertThat(hasImage(html, e.getValue())).as(e.getKey()).isTrue();
    }
  }

  /** An {@code <img src>} ending in {@code images/<name>} (legacy path, item.jsp img tag). */
  private static boolean hasImage(String html, String name) {
    return Pattern.compile(
            "<img\\b[^>]*\\bsrc\\s*=\\s*[\"'][^\"']*images/" + Pattern.quote(name) + "[\"']",
            Pattern.CASE_INSENSITIVE)
        .matcher(html)
        .find();
  }

  /** Previous/next links: links to the screen that carry a {@code start} parameter. */
  private static List<Link> pagingLinks(String html, String screen) {
    return Pages.links(html, screen).stream().filter(l -> l.params().containsKey("start")).toList();
  }

  private static Set<String> union(Set<String> a, Set<String> b) {
    Set<String> all = new LinkedHashSet<>(a);
    all.addAll(b);
    return all;
  }
}
