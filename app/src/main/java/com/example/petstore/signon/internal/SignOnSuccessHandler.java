package com.example.petstore.signon.internal;

import com.example.petstore.signon.SignOnUrls;
import com.example.petstore.signon.SignedOn;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.RequestCache;

/**
 * After a successful form login (design-spec §3, §9): publishes {@link SignedOn}, writes or deletes
 * {@code bp_signon} (FR-29), then returns to the saved page, else {@code main.screen} (FR-21,
 * FR-28). The session ID has already been changed by the session-fixation strategy (FR-27).
 */
class SignOnSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

  static final String REMEMBER_PARAMETER = "j_remember_username";

  private final ApplicationEventPublisher events;
  private final BpSignonCookie cookie;

  SignOnSuccessHandler(
      ApplicationEventPublisher events, BpSignonCookie cookie, RequestCache requestCache) {
    this.events = events;
    this.cookie = cookie;
    setRequestCache(requestCache);
    setDefaultTargetUrl(SignOnUrls.DEFAULT_TARGET);
  }

  @Override
  public void onAuthenticationSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException, ServletException {
    String username = authentication.getName();
    events.publishEvent(new SignedOn(username));
    var remembered =
        request.getParameter(REMEMBER_PARAMETER) != null
            ? cookie.remember(username)
            : cookie.forget();
    response.addHeader(HttpHeaders.SET_COOKIE, remembered.toString());
    super.onAuthenticationSuccess(request, response, authentication);
  }
}
