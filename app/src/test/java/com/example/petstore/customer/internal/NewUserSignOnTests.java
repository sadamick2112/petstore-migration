package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.signon.PendingRegistration;
import com.example.petstore.signon.SignedOn;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

/** Sign-up ends signed on as the new user only (FR-39, FR-40; design-spec §3). */
class NewUserSignOnTests {

  private final List<Object> events = new ArrayList<>();
  private final NewUserSignOn signOn =
      new NewUserSignOn(
          name -> new User(name, "hash", AuthorityUtils.createAuthorityList("ROLE_CUSTOMER")),
          events::add);

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void theSessionHoldsTheNewUserSecurityContextUnderANewSessionId() {
    MockHttpSession session = new MockHttpSession();
    String before = session.getId();
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(session);
    new PendingRegistration("ada", "hash").saveTo(session);

    signOn.signOn("ada", request, new MockHttpServletResponse());

    SecurityContext stored =
        (SecurityContext)
            session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
    assertThat(stored.getAuthentication().getName()).isEqualTo("ada");
    assertThat(stored.getAuthentication().isAuthenticated()).isTrue();
    assertThat(stored.getAuthentication().getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactly("ROLE_CUSTOMER");
    assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("ada");
    assertThat(session.getId()).isNotEqualTo(before);
  }

  @Test
  void publishesSignedOnAndClearsThePendingRegistration() {
    MockHttpSession session = new MockHttpSession();
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(session);
    new PendingRegistration("ada", "hash").saveTo(session);

    signOn.signOn("ada", request, new MockHttpServletResponse());

    assertThat(events).containsExactly(new SignedOn("ada"));
    assertThat(PendingRegistration.from(session)).isEmpty();
  }
}
