package com.example.petstore.customer.internal;

import com.example.petstore.signon.PendingRegistration;
import com.example.petstore.signon.SignedOn;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/**
 * Signs on the user that sign-up step 2 has just created (FR-39, FR-40; design-spec §3): the
 * session becomes that user's only, under a new session ID, then {@link SignedOn} is published and
 * the pending registration is cleared. The principal comes from the same {@link UserDetailsService}
 * as a form login, so both have the same authorities.
 */
@Component
class NewUserSignOn {

  private final UserDetailsService users;
  private final ApplicationEventPublisher events;
  private final SecurityContextRepository contexts = new HttpSessionSecurityContextRepository();
  private final SecurityContextHolderStrategy holder =
      SecurityContextHolder.getContextHolderStrategy();

  NewUserSignOn(UserDetailsService users, ApplicationEventPublisher events) {
    this.users = users;
    this.events = events;
  }

  void signOn(String username, HttpServletRequest request, HttpServletResponse response) {
    UserDetails user = users.loadUserByUsername(username);
    SecurityContext context = holder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    holder.setContext(context);
    request.changeSessionId();
    contexts.saveContext(context, request, response);
    PendingRegistration.clear(request.getSession(false));
    events.publishEvent(new SignedOn(username));
  }
}
