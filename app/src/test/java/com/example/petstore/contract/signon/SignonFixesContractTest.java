package com.example.petstore.contract.signon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.BaseMessages;
import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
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
 * Sign-on fixes: nested paths (FR-26, ADR-0010), session ID change and default target (FR-27,
 * FR-28, ADR-0009), cookie attributes (FR-30, ADR-0014), POST-only sign-off (FR-34 [signoff.do],
 * ADR-0011) and registration rules (FR-37, ADR-0012).
 *
 * <p>Legacy: {@code SignOnFilter.java:109-114,164-207}, {@code RequestProcessor.java:119-126},
 * {@code TemplateServlet.java:169-173}, {@code MainServlet.java:97-106}, {@code
 * P/docroot/banner.jsp:61-67}, {@code CreateUserHTMLAction.java:76-88}, {@code
 * CreateUserEJBAction.java:78-103}.
 */
@Tag("signon")
@Tag("deviation")
class SignonFixesContractTest extends SignonContract {

  SignonFixesContractTest(MockMvc mvc) {
    super(mvc);
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-26][ADR-0010] a nested path returns the localized 404 page")
  @CsvSource({
    "/x/customer.screen",
    "/x/customer.do",
    "/x/signon_welcome.screen",
    "/x/enter_order_information.screen"
  })
  void nestedPathIs404(String path) throws Exception {
    String html = page(get(path).session(sessionIn("ja_JP")), status().isNotFound());

    // The localized 404 (design-spec §10): ja banner text (P/docroot/ja/banner.jsp:63).
    assertThat(Pages.text(html)).contains(LegacyText.get("ja_JP", "banner.cart_link"));
  }

  @Test
  @DisplayName("[FR-26][ADR-0010] a POST with a token to a nested action returns the 404 page")
  void nestedPostIs404() throws Exception {
    MockHttpSession session = sessionIn("en_US");

    String html =
        page(
            post("/x/cart.do")
                .session(session)
                .param("action", "purchase")
                .param("itemId", "EST-1")
                .param(Csrf.PARAMETER, csrf(session)),
            status().isNotFound());

    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "banner.cart_link"));
  }

  @Test
  @DisplayName("[FR-27][ADR-0009] the session ID changes at sign-on")
  void sessionIdChanges() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    String before = session.getId();

    signOn(session, "j2ee", DEMO_PASSWORD, false);

    assertThat(session.getId()).isNotEqualTo(before);
  }

  @Test
  @DisplayName("[FR-28][ADR-0009] a sign-on with no saved request goes to main.screen")
  void noSavedRequestGoesToMain() throws Exception {
    MvcResult result = signOn(sessionIn("en_US"), "j2ee", DEMO_PASSWORD, false);

    assertThat(redirectPath(result)).isEqualTo("/petstore/main.screen");
  }

  @Test
  @DisplayName("[FR-30][ADR-0014] bp_signon is HttpOnly and SameSite=Lax")
  void cookieAttributes() throws Exception {
    MvcResult result = signOn(sessionIn("en_US"), "j2ee-ja", DEMO_PASSWORD, true);

    String cookie = setCookie(result, "bp_signon").orElseThrow();
    assertThat(cookie).startsWith("bp_signon=j2ee-ja;");
    assertThat(cookie).containsIgnoringCase("HttpOnly").containsIgnoringCase("SameSite=Lax");
  }

  @Test
  @DisplayName("[FR-34][ADR-0011] GET signoff.do returns 405 and keeps the user signed on")
  void getSignoffIs405() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee", DEMO_PASSWORD, false);

    mvc.perform(get("/signoff.do").session(session).accept(MediaType.TEXT_HTML))
        .andExpect(status().isMethodNotAllowed());

    assertThat(session.isInvalid()).isFalse();
    page(get("/signon_welcome.screen").session(session), status().isOk());
  }

  @Test
  @DisplayName("[FR-34][ADR-0011] POST signoff.do without the CSRF token gets 403")
  void postSignoffWithoutCsrfIs403() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee", DEMO_PASSWORD, false);

    mvc.perform(post("/signoff.do").session(session).accept(MediaType.TEXT_HTML))
        .andExpect(status().isForbidden());

    assertThat(session.isInvalid()).isFalse();
    page(get("/signon_welcome.screen").session(session), status().isOk());
  }

  @Test
  @DisplayName("[FR-34][ADR-0011] POST j_signon_check without the CSRF token gets 403")
  void signOnWithoutCsrfIs403() throws Exception {
    MockHttpSession session = sessionIn("en_US");

    mvc.perform(
            post("/j_signon_check")
                .session(session)
                .param("j_username", "j2ee")
                .param("j_password", DEMO_PASSWORD))
        .andExpect(status().isForbidden());

    mvc.perform(get("/signon_welcome.screen").session(session))
        .andExpect(forwardedUrl("/signon.screen"));
  }

  @ParameterizedTest(name = "{3}")
  @DisplayName("[FR-37][ADR-0012] a registration that breaks a rule re-renders the sign-up form")
  @CsvSource(
      delimiter = '|',
      value = {
        "'' | pw-for-tests | pw-for-tests | empty username | signup.username.required",
        "newuser1 | '' | '' | empty password | signup.password.required",
        "abcdefghijklmnopqrstuvwxyz | pw-for-tests | pw-for-tests | 26-character username | signup.username.size",
        "newuser1 | abcdefghijklmnopqrstuvwxyz | abcdefghijklmnopqrstuvwxyz | 26-character password | signup.password.size",
        "new%user | pw-for-tests | pw-for-tests | % in the username | signup.username.chars",
        "new*user | pw-for-tests | pw-for-tests | * in the username | signup.username.chars",
        "newuser1 | pw-for-tests | pw-for-tests-2 | confirmation differs | signup.password2.match"
      })
  void invalidRegistrationReRenders(
      String user, String password, String repeat, String rule, String errorKey) throws Exception {
    MockHttpSession session = sessionIn("en_US");

    String html =
        page(
            post("/createuser.do")
                .session(session)
                .param("j_username", user)
                .param("j_password", password)
                .param("j_password_2", repeat)
                .param(Csrf.PARAMETER, csrf(session)),
            status().isOk());

    // design-spec §2: "re-rendered sign-up form" (signon.jsp:131-176), not the create_customer
    // form (createcustomer.do), so nothing moves on to account creation.
    assertThat(Pages.forms(html)).anyMatch(f -> f.action().endsWith("/createuser.do"));
    assertThat(Pages.forms(html)).noneMatch(f -> f.action().endsWith("/createcustomer.do"));
    assertThat(Pages.text(html)).contains(LegacyText.get("en_US", "signon.signup_button"));
    // ADR-0016 addendum: the field error is the English base text in en_US (design-spec §8 key).
    assertThat(Pages.text(html)).contains(BaseMessages.get(errorKey));
  }
}
