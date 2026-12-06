package com.example.petstore.contract.signon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.contract.support.Pages.Form;
import jakarta.servlet.http.Cookie;
import java.util.Map;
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
 * Sign-on behavior kept from legacy: FR-21, FR-22, FR-23, FR-24 [signon_welcome.screen], FR-29,
 * FR-31 [sign-on form], FR-32, FR-33, FR-38, FR-52.
 *
 * <p>Legacy: {@code SignOnFilter.java:79,106-207}, {@code P/docroot/signon.jsp:53-128}, {@code
 * P/docroot/WEB-INF/signon-config.xml:50-79}, {@code SignOffHTMLAction.java:69-82}, {@code
 * P/docroot/banner.jsp:61-67}, {@code CreateUserEJBAction.java:84-101}. Demo users: {@code
 * P/docroot/populate/Populate-UTF8.xml:72-84}. Texts: {@code contract/text/<locale>.tsv}.
 */
@Tag("signon")
@Tag("parity")
class SignonContractTest extends SignonContract {

  SignonContractTest(MockMvc mvc) {
    super(mvc);
  }

  @Test
  @DisplayName("[FR-21] the sign-on form posts j_username and j_password to j_signon_check")
  void signOnFormFields() throws Exception {
    // signon.jsp:53-128: form existingcustomer, action j_signon_check, method POST.
    String html = page(get("/signon.screen"), status().isOk());

    assertThat(Pages.forms(html))
        .filteredOn(f -> f.action().endsWith("/j_signon_check"))
        .singleElement()
        .satisfies((Form f) -> {
          assertThat(f.method()).isEqualTo("post");
          assertThat(f.fields()).containsKeys("j_username", "j_password");
        });
  }

  @Test
  @DisplayName("[FR-21] valid credentials return the user to the page first requested")
  void returnsToTheRequestedPage() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    mvc.perform(get("/signon_welcome.screen").session(session).accept(MediaType.TEXT_HTML));

    MvcResult result = signOn(session, "j2ee", DEMO_PASSWORD, false);

    assertThat(redirectPath(result)).isEqualTo("/petstore/signon_welcome.screen");
    assertThat(redirectQuery(result)).isNull();
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-22] each demo user signs on with the demo password")
  @CsvSource({
    // Preferred languages: Populate-UTF8.xml:139 j2ee, :168 j2ee-ja, :110 shopper, :197 j2ee-zh.
    "j2ee, en_US",
    "j2ee-ja, ja_JP",
    "shopper, en_US",
    "j2ee-zh, zh_CN"
  })
  void demoUsersSignOn(String user, String locale) throws Exception {
    MockHttpSession session = sessionIn("en_US");

    MvcResult result = signOn(session, user, DEMO_PASSWORD, false);

    assertThat(redirectPath(result)).isNotEqualTo("/petstore/signon_error.screen");
    // Signed on: the protected welcome page renders instead of forwarding to the sign-on form.
    // (Not asserted by title: sign-on sets each user's own preferred locale, FR-18.)
    MvcResult welcome =
        mvc.perform(get("/signon_welcome.screen").session(session).accept(MediaType.TEXT_HTML))
            .andExpect(status().isOk())
            .andExpect(forwardedUrl(null))
            .andReturn();
    // Signed on: the banner shows Sign out in the user's own locale (banner.jsp:66; ja/zh :67).
    // The locale itself is FR-18, asserted in the customer slice (AccountContractTest); here only
    // "signed on", so the banner may be in any of the three locales (owner decision, T-SIGNON).
    assertThat(Pages.text(Pages.body(welcome)))
        .containsAnyOf(
            LegacyText.get("en_US", "banner.sign_out"),
            LegacyText.get("ja_JP", "banner.sign_out"),
            LegacyText.get("zh_CN", "banner.sign_out"));
  }

  @Test
  @DisplayName("[FR-23] unknown user and wrong password go to the same sign-on error page")
  void unknownUserAndWrongPasswordLookTheSame() throws Exception {
    MockHttpSession unknown = sessionIn("en_US");
    MockHttpSession wrong = sessionIn("en_US");

    MvcResult unknownUser = signOn(unknown, "nobody-here", DEMO_PASSWORD, false);
    MvcResult wrongPassword = signOn(wrong, "j2ee", "not-the-password", false);

    assertThat(redirectPath(unknownUser)).isEqualTo("/petstore/signon_error.screen");
    assertThat(redirectPath(wrongPassword)).isEqualTo("/petstore/signon_error.screen");

    String a = withoutTokens(page(get("/signon_error.screen").session(unknown), status().isOk()));
    String b = withoutTokens(page(get("/signon_error.screen").session(wrong), status().isOk()));
    assertThat(a).isEqualTo(b);
    // signon_failed.jsp:44-46.
    assertThat(Pages.text(a))
        .contains(LegacyText.get("en_US", "signon_error.heading"))
        .contains(LegacyText.get("en_US", "signon_error.message"));
  }

  @Test
  @DisplayName("[FR-24] an anonymous signon_welcome.screen shows the sign-on form at the same URL")
  void protectedPageForwardsToSignOn() throws Exception {
    // signon-config.xml:50-79 protects signon_welcome.screen; SignOnFilter.java:135-148 forwards.
    MvcResult result =
        mvc.perform(get("/signon_welcome.screen").session(sessionIn("en_US")))
            .andExpect(status().isOk())
            .andExpect(forwardedUrl("/signon.screen"))
            .andReturn();

    assertThat(result.getResponse().getHeader("Location")).isNull();
  }

  @Test
  @DisplayName("[FR-24] after sign-on the user is returned to signon_welcome.screen")
  void returnsToWelcomeAfterSignOn() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    mvc.perform(get("/signon_welcome.screen").session(session)).andExpect(status().isOk());

    MvcResult result = signOn(session, "shopper", DEMO_PASSWORD, false);

    assertThat(redirectPath(result)).isEqualTo("/petstore/signon_welcome.screen");
    assertThat(page(get("/signon_welcome.screen").session(session), status().isOk()))
        .contains(LegacyText.get("en_US", "signon_welcome.title"));
  }

  @Test
  @DisplayName("[FR-29] remember me sets bp_signon with the username for 31 days")
  void rememberMeSetsTheCookie() throws Exception {
    MvcResult result = signOn(sessionIn("en_US"), "shopper", DEMO_PASSWORD, true);

    // SignOnFilter.java:164-183: cookie bp_signon = username, max age 60*60*24*31 = 2678400.
    String cookie = setCookie(result, "bp_signon").orElseThrow();
    assertThat(cookie).startsWith("bp_signon=shopper;");
    assertThat(cookie).containsIgnoringCase("Max-Age=2678400");
  }

  @Test
  @DisplayName("[FR-29] the sign-on form pre-fills the username from bp_signon")
  void cookiePrefillsTheUsername() throws Exception {
    // signon.jsp:65-73: j_username = cookie value, j_password empty.
    String html =
        page(get("/signon.screen").cookie(new Cookie("bp_signon", "shopper")), status().isOk());

    Map<String, String> fields = signOnForm(html).fields();
    assertThat(fields).containsEntry("j_username", "shopper").containsEntry("j_password", "");
  }

  @Test
  @DisplayName("[FR-29] signing on without remember me deletes bp_signon")
  void signingOnWithoutTheBoxDeletesTheCookie() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    MvcResult result =
        mvc.perform(
                post("/j_signon_check")
                    .session(session)
                    .cookie(new Cookie("bp_signon", "shopper"))
                    .param("j_username", "shopper")
                    .param("j_password", DEMO_PASSWORD)
                    .param(Csrf.PARAMETER, csrf(session)))
            .andExpect(status().isFound())
            .andReturn();

    String cookie = setCookie(result, "bp_signon").orElseThrow();
    assertThat(cookie).containsIgnoringCase("Max-Age=0");
  }

  @Test
  @DisplayName("[FR-29] the bp_signon cookie never authenticates")
  void cookieNeverAuthenticates() throws Exception {
    mvc.perform(
            get("/signon_welcome.screen")
                .session(sessionIn("en_US"))
                .cookie(new Cookie("bp_signon", "j2ee")))
        .andExpect(forwardedUrl("/signon.screen"));
  }

  @Test
  @DisplayName("[FR-31] with demo pre-fill the sign-on form holds the demo account")
  void demoPrefill() throws Exception {
    // signon.jsp:91-109 without a cookie: j_username j2ee, j_password j2ee (DEMO VALUES).
    Map<String, String> fields = signOnForm(page(get("/signon.screen"), status().isOk())).fields();

    assertThat(fields)
        .containsEntry("j_username", "j2ee")
        .containsEntry("j_password", DEMO_PASSWORD);
  }

  @Test
  @DisplayName("[FR-32] the anonymous banner shows Sign in, Account, Cart, search and locales")
  void anonymousBanner() throws Exception {
    String html = page(get("/main.screen").session(sessionIn("en_US")), status().isOk());

    // banner.jsp:58-99.
    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "banner.sign_in"));
    assertThat(linkPaths(html, "signon_welcome.screen")).isNotEmpty();
    assertBannerLinks(html);
  }

  @Test
  @DisplayName("[FR-32] the signed-on banner shows Sign out instead of Sign in")
  void signedOnBanner() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee", DEMO_PASSWORD, false);

    String html = page(get("/main.screen").session(session), status().isOk());

    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "banner.sign_out"));
    assertThat(linkPaths(html, "signon_welcome.screen")).isEmpty();
    // ADR-0011: sign-off is a POST form.
    assertThat(Pages.forms(html))
        .anyMatch(f -> f.method().equals("post") && f.action().endsWith("/signoff.do"));
    assertBannerLinks(html);
  }

  private static void assertBannerLinks(String html) {
    assertThat(linkPaths(html, "customer.do")).isNotEmpty();
    assertThat(linkPaths(html, "cart.do")).isNotEmpty();
    assertThat(Pages.forms(html))
        .anyMatch(f -> f.action().endsWith("/search.screen") && f.fields().containsKey("keywords"));
    assertThat(Pages.links(html, "changelocale.do"))
        .extracting(l -> l.params().get("locale"))
        .contains("en_US", "ja_JP", "zh_CN");
  }

  @Test
  @DisplayName("[FR-33] sign-off ends the session, keeps the locale and empties the cart")
  void signOffKeepsLocaleWithFreshCart() throws Exception {
    MockHttpSession session = sessionIn("ja_JP");
    mvc.perform(
            post("/cart.do")
                .session(session)
                .param("action", "purchase")
                .param("itemId", "EST-1")
                .param(Csrf.PARAMETER, csrf(session)))
        .andExpect(status().isFound());
    signOn(session, demoUser("ja_JP"), DEMO_PASSWORD, false);

    MvcResult result =
        mvc.perform(
                post("/signoff.do")
                    .session(session)
                    .param(Csrf.PARAMETER, csrf(session))
                    .accept(MediaType.TEXT_HTML))
            .andExpect(status().isOk())
            .andReturn();

    // ja signoff.jsp has no heading (empty-keys.tsv); its thanks and come-again texts
    // (contract/text/ja_JP.tsv signoff.thanks, signoff.come_again).
    assertThat(Pages.text(Pages.body(result)))
        .contains(LegacyText.get("ja_JP", "signoff.thanks"))
        .contains(LegacyText.get("ja_JP", "signoff.come_again"));
    assertThat(session.isInvalid()).isTrue();
    MockHttpSession fresh = (MockHttpSession) result.getRequest().getSession(false);
    assertThat(fresh).isNotNull();
    assertThat(Pages.text(page(get("/cart.screen").session(fresh), status().isOk())))
        .contains(LegacyText.get("ja_JP", "cart.empty"));
    mvc.perform(get("/signon_welcome.screen").session(fresh))
        .andExpect(forwardedUrl("/signon.screen"));
  }

  @Test
  @DisplayName("[FR-38] registering an existing username shows duplicate_account.screen")
  void duplicateUsername() throws Exception {
    MockHttpSession session = sessionIn("en_US");

    String html =
        page(
            post("/createuser.do")
                .session(session)
                .param("j_username", "j2ee")
                .param("j_password", TEST_PASSWORD)
                .param("j_password_2", TEST_PASSWORD)
                .param(Csrf.PARAMETER, csrf(session)),
            status().isOk());

    // duplicate_account.jsp:44-48.
    assertThat(Pages.text(html))
        .contains(LegacyText.get("en_US", "duplicate_account.heading"))
        .contains(LegacyText.get("en_US", "duplicate_account.message"));
  }

  @Test
  @DisplayName("[FR-52] the cart needs no sign-on and is kept at sign-on")
  void cartIsKeptAtSignOn() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    mvc.perform(
            post("/cart.do")
                .session(session)
                .param("action", "purchase")
                .param("itemId", "EST-1")
                .param(Csrf.PARAMETER, csrf(session)))
        .andExpect(status().isFound());

    signOn(session, "j2ee", DEMO_PASSWORD, false);

    String cart = page(get("/cart.screen").session(session), status().isOk());
    assertThat(Pages.links(cart, "item.screen"))
        .extracting(l -> l.params().get("item_id"))
        .contains("EST-1");
  }

  private static Form signOnForm(String html) {
    return Pages.forms(html).stream()
        .filter(f -> f.action().endsWith("/j_signon_check"))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No j_signon_check form"));
  }

  /** The page without CSRF token values, which differ per render. */
  private static String withoutTokens(String html) {
    return html.replaceAll("(name=\"_csrf\"[^>]*value=\")[^\"]*\"", "$1\"")
        .replaceAll("(value=\")[^\"]*(\"[^>]*name=\"_csrf\")", "$1$2");
  }
}
