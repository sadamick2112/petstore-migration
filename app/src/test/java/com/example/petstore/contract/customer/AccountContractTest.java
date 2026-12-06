package com.example.petstore.contract.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.contract.support.Pages.Form;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Account behavior kept from legacy: FR-13, FR-18, FR-24 [customer.screen, customer.do], FR-31
 * [create-customer form], FR-35, FR-36, FR-42, FR-43.
 *
 * <p>Legacy: {@code P/docroot/mylist.jsp}, {@code advice_banner.jsp}, {@code
 * BannerHelper.java:59-72}, {@code SignOnNotifier.java:139-141}, {@code
 * CustomerEJBAction.java:84-145}, {@code P/docroot/WEB-INF/signon-config.xml:50-79}, {@code
 * P/docroot/signon.jsp:131-183}, {@code create_customer.jsp}, {@code customer.jsp}, {@code
 * edit_customer.jsp}, {@code UserEJB.java:61-81}. Seed: {@code
 * P/docroot/populate/Populate-UTF8.xml} (lines cited).
 */
@Tag("customer")
@Tag("parity")
class AccountContractTest extends CustomerContract {

  AccountContractTest(MockMvc mvc) {
    super(mvc);
  }

  private static Set<String> productLinks(String html) {
    Set<String> ids = new LinkedHashSet<>();
    Pages.links(html, "product.screen").forEach(l -> ids.add(l.params().get("product_id")));
    return ids;
  }

  private static boolean hasImage(String html, String name) {
    return Pattern.compile("src\\s*=\\s*[\"'][^\"']*images/" + Pattern.quote(name) + "[\"']")
        .matcher(html)
        .find();
  }

  @Test
  @DisplayName("[FR-13] my list shows the favourite category's products; banner off shows none")
  void myListForJ2ee() throws Exception {
    // j2ee: REPTILES, my-list true, banner false (Populate-UTF8.xml:140-142). REPTILES products:
    // RP-SN-01 Rattlesnake (:450), RP-LI-02 Iguana (:467). mylist.jsp:62-93 (count 10).
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee", DEMO_PASSWORD);

    String html = page(get("/main.screen").session(session), status().isOk());

    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "mylist.heading"));
    assertThat(productLinks(html)).containsExactlyInAnyOrder("RP-SN-01", "RP-LI-02");
    assertThat(Pages.text(html)).contains("Rattlesnake", "Iguana");
    assertThat(hasImage(html, "banner_reptiles.gif")).isFalse();
  }

  @Test
  @DisplayName("[FR-13] with both preferences on, my list and the category banner are shown")
  void myListAndBannerOn() throws Exception {
    // FISH products FI-SW-01, FI-SW-02, FI-FW-01, FI-FW-02 (Populate-UTF8.xml:278-345);
    // BannerHelper.java:70: FISH -> banner_fish.gif (advice_banner.jsp:68).
    MockHttpSession session = signUp("en_US", "mylistuser", newAccount());

    String html = page(get("/main.screen").session(session), status().isOk());

    assertThat(productLinks(html))
        .containsExactlyInAnyOrder("FI-SW-01", "FI-SW-02", "FI-FW-01", "FI-FW-02");
    assertThat(hasImage(html, "banner_fish.gif")).isTrue();
  }

  @Test
  @DisplayName("[FR-13] with both preferences off, neither my list nor the banner is shown")
  void myListAndBannerOff() throws Exception {
    Map<String, String> account = new LinkedHashMap<>(newAccount());
    account.remove("mylist_on");
    account.remove("banners_on");
    MockHttpSession session = signUp("en_US", "nolistuser", account);

    String html = page(get("/main.screen").session(session), status().isOk());

    assertThat(Pages.text(html)).doesNotContain(LegacyText.get("en_US", "mylist.heading"));
    assertThat(productLinks(html)).isEmpty();
    assertThat(hasImage(html, "banner_fish.gif")).isFalse();
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-18] sign-on sets the locale from the profile's preferred language")
  @CsvSource({"j2ee-ja, ja_JP", "j2ee-zh, zh_CN", "j2ee, en_US"})
  void signOnSetsTheLocale(String user, String locale) throws Exception {
    // Preferred languages: Populate-UTF8.xml:168 ja_JP, :197 zh_CN, :139 en_US.
    MockHttpSession session = sessionIn("en_US".equals(locale) ? "zh_CN" : "en_US");
    signOn(session, user, DEMO_PASSWORD);

    String html = page(get("/main.screen").session(session), status().isOk());

    assertThat(Pages.text(html)).contains(LegacyText.get(locale, "main.title"));
  }

  @Test
  @DisplayName("[FR-18] account creation sets the locale from the chosen language")
  void signUpSetsTheLocale() throws Exception {
    Map<String, String> account = new LinkedHashMap<>(newAccount());
    account.put("language", "zh_CN");
    MockHttpSession session = signUp("en_US", "zhuser", account);

    assertThat(Pages.text(page(get("/main.screen").session(session), status().isOk())))
        .contains(LegacyText.get("zh_CN", "main.title"));
  }

  @Test
  @DisplayName("[FR-18] sign-off keeps the current locale")
  void signOffKeepsTheLocale() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee-ja", DEMO_PASSWORD);

    MvcResult result =
        mvc.perform(
                post("/signoff.do")
                    .session(session)
                    .param(Csrf.PARAMETER, csrf(session))
                    .accept(MediaType.TEXT_HTML))
            .andExpect(status().isOk())
            .andReturn();
    MockHttpSession fresh = (MockHttpSession) result.getRequest().getSession(false);

    assertThat(Pages.text(page(get("/main.screen").session(fresh), status().isOk())))
        .contains(LegacyText.get("ja_JP", "main.title"));
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-24] an anonymous account page shows the sign-on form, then returns to it")
  @CsvSource({"/customer.screen", "/customer.do"})
  void accountPagesNeedSignOn(String path) throws Exception {
    // signon-config.xml:50-79; design-spec §9 forward, saved request without ?continue.
    MockHttpSession session = sessionIn("en_US");
    mvc.perform(get(path).session(session))
        .andExpect(status().isOk())
        .andExpect(forwardedUrl("/signon.screen"));

    MvcResult result = signOn(session, "j2ee", DEMO_PASSWORD);

    assertThat(redirectPath(result)).isEqualTo("/petstore" + path);
    assertThat(result.getResponse().getHeader("Location")).doesNotContain("?");
    page(get(path).session(session), status().isOk());
  }

  @Test
  @DisplayName("[FR-31] with demo pre-fill the create-customer form holds the demo values")
  void createCustomerPrefill() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    String html =
        Pages.body(
            createUser(session, "prefill1", NEW_PASSWORD, NEW_PASSWORD)
                .andExpect(status().isOk())
                .andReturn());

    // create_customer.jsp:56-134 (DEMO VALUES).
    assertThat(createForm(html).fields())
        .containsEntry("given_name_a", "Duke")
        .containsEntry("family_name_a", "BluesPrints")
        .containsEntry("address_1_a", "1234 Moon Way")
        .containsEntry("city_a", "Sunville")
        .containsEntry("postal_code_a", "10001")
        .containsEntry("telephone_number_a", "408-555-5555")
        .containsEntry("email_a", "aaa@bbb.ccc")
        .containsEntry("credit_card_number", "0100-0010-0001");
  }

  @Test
  @DisplayName("[FR-35] the new-customer form posts to createuser.do and leads to create_customer")
  void newCustomerForm() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    String signon = page(get("/signon.screen").session(session), status().isOk());

    // signon.jsp:131-183: form newcustomer, action createuser.do, POST, three fields.
    assertThat(Pages.forms(signon))
        .filteredOn(f -> f.action().endsWith("/createuser.do"))
        .singleElement()
        .satisfies((Form f) -> {
          assertThat(f.method()).isEqualTo("post");
          assertThat(f.fields()).containsKeys("j_username", "j_password", "j_password_2");
        });

    String html =
        Pages.body(
            createUser(session, "newcust1", NEW_PASSWORD, NEW_PASSWORD)
                .andExpect(status().isOk())
                .andReturn());
    // mappings.xml:86-88 -> create_customer.screen (title: screendefinitions_en_US.xml).
    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "create_customer.title"));
    assertThat(createForm(html)).isNotNull();
  }

  @ParameterizedTest(name = "{2}")
  @DisplayName("[FR-36] registration accepts up to 25 characters and no minimum password length")
  @CsvSource({
    "abcdefghijklmnopqrstuvwxy, pw, 25-character username",
    "user25pw, abcdefghijklmnopqrstuvwxy, 25-character password",
    "user1pw, x, 1-character password"
  })
  void registrationLimits(String user, String password, String rule) throws Exception {
    // UserEJB.java:61-81 / UserLocal.java:46-47: 25-character limits, no minimum.
    String html =
        Pages.body(
            createUser(sessionIn("en_US"), user, password, password)
                .andExpect(status().isOk())
                .andReturn());

    assertThat(createForm(html)).isNotNull();
  }

  @Test
  @DisplayName("[FR-42] customer.do shows the account read-only with an edit link")
  void customerViewShowsTheAccount() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee", DEMO_PASSWORD);

    String html = page(get("/customer.do").session(session), status().isOk());
    String text = Pages.text(html);

    // Populate-UTF8.xml:119-142; customer.jsp shows expiry as month / year (:141).
    assertThat(text)
        .contains("ABC", "XYZ", "1234 Anywhere Street", "Unit 555", "Palo Alto", "94303")
        .contains("aaa@bbb.ccc", "555-555-5555", "Meow Card")
        .contains(LegacyText.get("en_US", "customer.heading"));
    assertThat(Pattern.compile("04\\s*/\\s*04").matcher(text).find()).isTrue();
    assertThat(Pages.links(html, "update_customer.screen")).isNotEmpty();
    // Read-only: no form posts to customer.do.
    assertThat(Pages.forms(html)).noneMatch(f -> f.action().endsWith("/customer.do"));
  }

  @Test
  @DisplayName("[FR-43] the edit form posts action=update and the saved values are shown")
  void editSavesAndShows() throws Exception {
    MockHttpSession session = signUp("en_US", "edituser1", newAccount());
    String form = page(get("/update_customer.screen").session(session), status().isOk());

    // edit_customer.jsp:49-50: form to customer.do with action=update.
    assertThat(Pages.forms(form))
        .anyMatch(f ->
            f.method().equals("post")
                && f.action().endsWith("/customer.do")
                && "update".equals(f.fields().get("action")));

    Map<String, String> changed = new LinkedHashMap<>(newAccount());
    changed.put("family_name_a", "Changedname");
    changed.put("credit_card_number", "");
    changed.put("language", "ja_JP");
    MvcResult result = updateAccount(session, changed).andExpect(status().isFound()).andReturn();

    assertThat(redirectPath(result)).isEqualTo("/petstore/customer.screen");
    String view = Pages.text(page(get("/customer.screen").session(session), status().isOk()));
    assertThat(view).contains("Changedname").contains(LegacyText.get("ja_JP", "customer.title"));
  }

  private static Form createForm(String html) {
    return Pages.forms(html).stream()
        .filter(f -> f.action().endsWith("/createcustomer.do"))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No createcustomer.do form"));
  }
}
