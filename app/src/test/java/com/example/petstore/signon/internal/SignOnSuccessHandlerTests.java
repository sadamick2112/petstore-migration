package com.example.petstore.signon.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.signon.SignedOn;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;

/** What happens after authentication: event, cookie, redirect (FR-21, FR-28, FR-29). */
class SignOnSuccessHandlerTests {

  private final List<Object> events = new ArrayList<>();
  private final HttpSessionRequestCache cache = new HttpSessionRequestCache();

  {
    // As in SecurityConfig: the return redirect is the exact original URL, with no "?continue".
    cache.setMatchingRequestParameterName(null);
  }

  private final MockHttpServletRequest request = new MockHttpServletRequest();
  private final MockHttpServletResponse response = new MockHttpServletResponse();
  private final UsernamePasswordAuthenticationToken auth =
      UsernamePasswordAuthenticationToken.authenticated("shopper", null, List.of());

  private SignOnSuccessHandler handler(boolean secure) {
    return new SignOnSuccessHandler(events::add, new BpSignonCookie(secure), cache);
  }

  @Test
  void publishesSignedOnWithTheUsername() throws Exception {
    handler(false).onAuthenticationSuccess(request, response, auth);

    assertThat(events).containsExactly(new SignedOn("shopper"));
  }

  @Test
  void goesToTheMainScreenWhenNothingWasRequestedFirst() throws Exception {
    request.setContextPath("/petstore");

    handler(false).onAuthenticationSuccess(request, response, auth);

    assertThat(response.getRedirectedUrl()).isEqualTo("/petstore/main.screen");
  }

  @Test
  void returnsToTheSavedRequestWithoutExtraParameters() throws Exception {
    MockHttpServletRequest original =
        new MockHttpServletRequest("GET", "/petstore/customer.screen");
    original.setContextPath("/petstore");
    original.setServletPath("");
    cache.saveRequest(original, new MockHttpServletResponse());
    request.setSession(original.getSession());
    request.setContextPath("/petstore");

    handler(false).onAuthenticationSuccess(request, response, auth);

    assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost/petstore/customer.screen");
  }

  @Test
  void ticketBoxWritesTheCookie() throws Exception {
    request.setParameter("j_remember_username", "on");

    handler(false).onAuthenticationSuccess(request, response, auth);

    assertThat(response.getHeader("Set-Cookie"))
        .startsWith("bp_signon=shopper;")
        .contains("Max-Age=2678400");
  }

  @Test
  void noBoxDeletesTheCookie() throws Exception {
    handler(true).onAuthenticationSuccess(request, response, auth);

    assertThat(response.getHeader("Set-Cookie")).contains("Max-Age=0").contains("Secure");
  }
}
