package com.example.petstore.contract.signon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-19 [sign-on screens]: {@code signon}, {@code signon_error}, {@code signon_welcome}, {@code
 * signoff} and {@code duplicate_account} show the legacy visible text of the current locale
 * (including partly English ja_JP titles, AUD-62). Expected texts: the rows of {@code
 * contract/text/<locale>.tsv} for each screen, each citing its legacy line ({@code
 * P/docroot/signon.jsp}, {@code signon_failed.jsp}, {@code signoff.jsp}, {@code
 * duplicate_account.jsp}, their {@code ja/} and {@code zh/} copies, and {@code
 * screendefinitions_<locale>.xml}).
 */
@Tag("signon")
@Tag("parity")
class SignonTextContractTest extends SignonContract {

  SignonTextContractTest(MockMvc mvc) {
    super(mvc);
  }

  private String screenText(String locale, String screen) throws Exception {
    MockHttpSession session = sessionIn(locale);
    return Pages.text(
        switch (screen) {
          case "signon" -> page(get("/signon.screen").session(session), status().isOk());
          case "signon_error" ->
              page(get("/signon_error.screen").session(session), status().isOk());
          case "signon_welcome" -> {
            signOn(session, demoUser(locale), DEMO_PASSWORD, false);
            yield page(get("/signon_welcome.screen").session(session), status().isOk());
          }
          case "signoff" -> {
            signOn(session, demoUser(locale), DEMO_PASSWORD, false);
            yield Pages.body(
                mvc.perform(
                        post("/signoff.do")
                            .session(session)
                            .param(Csrf.PARAMETER, csrf(session))
                            .accept(MediaType.TEXT_HTML))
                    .andExpect(status().isOk())
                    .andReturn());
          }
          case "duplicate_account" ->
              page(
                  post("/createuser.do")
                      .session(session)
                      .param("j_username", "j2ee")
                      .param("j_password", TEST_PASSWORD)
                      .param("j_password_2", TEST_PASSWORD)
                      .param(Csrf.PARAMETER, csrf(session)),
                  status().isOk());
          default -> throw new IllegalArgumentException(screen);
        });
  }

  @ParameterizedTest(name = "{0} {1}")
  @DisplayName("[FR-19] each sign-on screen shows its legacy text")
  @CsvSource({
    "en_US, signon",
    "en_US, signon_error",
    "en_US, signon_welcome",
    "en_US, signoff",
    "en_US, duplicate_account",
    "ja_JP, signon",
    "ja_JP, signon_error",
    "ja_JP, signon_welcome",
    "ja_JP, signoff",
    "ja_JP, duplicate_account",
    "zh_CN, signon",
    "zh_CN, signon_error",
    "zh_CN, signon_welcome",
    "zh_CN, signoff",
    "zh_CN, duplicate_account"
  })
  void screenShowsLegacyText(String locale, String screen) throws Exception {
    String text = screenText(locale, screen);

    Map<String, String> expected = new LinkedHashMap<>(LegacyText.screen(locale, screen));
    if (screen.equals("signon_welcome")) {
      // Signed on: the banner shows Sign out (banner.jsp:66; ja/zh banner.jsp:67).
      expected.put("banner.sign_out", LegacyText.get(locale, "banner.sign_out"));
    }
    assertThat(expected).isNotEmpty();
    expected.forEach((key, value) -> assertThat(text).as(key).contains(value));
  }
}
