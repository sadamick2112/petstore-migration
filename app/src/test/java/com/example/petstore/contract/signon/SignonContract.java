package com.example.petstore.contract.signon;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.ContractTestBase;
import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.Pages;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Browser-like steps for the {@code signon} slice (design-spec §9: form login at {@code
 * j_signon_check} with {@code j_username}/{@code j_password}, failure URL {@code
 * signon_error.screen}).
 */
abstract class SignonContract extends ContractTestBase {

  /**
   * DEMO VALUE ONLY: the legacy demo password of all four demo users ({@code
   * P/docroot/populate/Populate-UTF8.xml:72-84}); never a real credential.
   */
  static final String DEMO_PASSWORD = "j2ee";

  /** A test-only password for sign-up attempts; not a real credential. */
  static final String TEST_PASSWORD = "pw-for-tests";

  /**
   * The demo user whose preferred language is the locale ({@code Populate-UTF8.xml:139} j2ee en_US,
   * :168 j2ee-ja ja_JP, :197 j2ee-zh zh_CN). Sign-on sets the session locale from it (FR-18), so a
   * test that signs on keeps its locale only with this user.
   */
  static String demoUser(String locale) {
    return switch (locale) {
      case "ja_JP" -> "j2ee-ja";
      case "zh_CN" -> "j2ee-zh";
      default -> "j2ee";
    };
  }

  SignonContract(MockMvc mvc) {
    super(mvc);
  }

  MockHttpSession sessionIn(String locale) throws Exception {
    MockHttpSession session = new MockHttpSession();
    mvc.perform(get("/changelocale.do?locale={locale}", locale).session(session))
        .andExpect(status().isFound());
    return session;
  }

  String page(MockHttpServletRequestBuilder request, ResultMatcher expected) throws Exception {
    return Pages.body(
        mvc.perform(request.accept(MediaType.TEXT_HTML)).andExpect(expected).andReturn());
  }

  /** The session's CSRF token, read from the sign-on form. */
  String csrf(MockHttpSession session) throws Exception {
    return Csrf.tokenIn(page(get("/signon.screen").session(session), status().isOk()));
  }

  /** POST {@code j_signon_check}; {@code remember} adds {@code j_remember_username}. */
  MvcResult signOn(MockHttpSession session, String user, String password, boolean remember)
      throws Exception {
    MockHttpServletRequestBuilder request =
        post("/j_signon_check")
            .session(session)
            .param("j_username", user)
            .param("j_password", password)
            .param(Csrf.PARAMETER, csrf(session));
    if (remember) {
      request.param("j_remember_username", "on");
    }
    return mvc.perform(request.accept(MediaType.TEXT_HTML))
        .andExpect(status().isFound())
        .andReturn();
  }

  /** The path of a redirect's Location. */
  static String redirectPath(MvcResult result) {
    String location = result.getResponse().getHeader(HttpHeaders.LOCATION);
    if (location == null) {
      throw new AssertionError("No Location header");
    }
    return java.net.URI.create(location).getPath();
  }

  static String redirectQuery(MvcResult result) {
    return java.net.URI.create(result.getResponse().getHeader(HttpHeaders.LOCATION)).getRawQuery();
  }

  /** The {@code Set-Cookie} header for a cookie name, if any. */
  static Optional<String> setCookie(MvcResult result, String name) {
    List<String> headers = new ArrayList<>(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE));
    return headers.stream().filter(h -> h.startsWith(name + "=")).findFirst();
  }

  /** Distinct link targets (paths) of a page ending in {@code suffix}. */
  static LinkedHashSet<String> linkPaths(String html, String suffix) {
    LinkedHashSet<String> paths = new LinkedHashSet<>();
    Pages.links(html, suffix).forEach(l -> paths.add(l.path()));
    return paths;
  }
}
