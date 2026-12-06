package com.example.petstore.signon.internal;

import com.example.petstore.signon.SignOnUrls;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * The application's single {@link SecurityFilterChain} (design-spec §9, ADR-0009 to ADR-0011): form
 * login on the legacy URLs, the protected pages, the server-side forward to the sign-on form with
 * the original URL kept, and CSRF with the session token repository ({@code X-CSRF-TOKEN}).
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

  /** Pages and endpoints that need sign-on (ADR-0010). Exact paths: nested paths are 404. */
  static final String[] PROTECTED_PATHS = {
    "/customer.screen",
    "/customer.do",
    "/enter_order_information.screen",
    "/signon_welcome.screen",
    "/order.do",
    "/update_customer.screen",
    "/api/v1/account/**",
    "/api/v1/orders/**"
  };

  private static final String API_PREFIX = "/api/";

  /** Static, so that the seed migration and the filter chain can both use it early (ADR-0012). */
  @Bean
  static PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  /**
   * The saved-request store. The return redirect is the exact original URL, with no "?continue"
   * (FR-21, FR-24). It is a bean so that sign-up step 2 returns the same way (FR-39).
   */
  @Bean
  RequestCache requestCache() {
    HttpSessionRequestCache requestCache = new HttpSessionRequestCache();
    requestCache.setMatchingRequestParameterName(null);
    return requestCache;
  }

  @Bean
  BpSignonCookie bpSignonCookie(
      @Value("${server.servlet.session.cookie.secure:false}") boolean secure) {
    return new BpSignonCookie(secure);
  }

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      ApplicationEventPublisher events,
      BpSignonCookie bpSignonCookie,
      RequestCache requestCache)
      throws Exception {
    LoginUrlAuthenticationEntryPoint forwardToSignOn =
        new LoginUrlAuthenticationEntryPoint(SignOnUrls.SIGNON_SCREEN);
    forwardToSignOn.setUseForward(true);
    RequestMatcher api = request -> isApi(request.getRequestURI(), request.getContextPath());

    return http.authorizeHttpRequests(
            auth -> auth.requestMatchers(PROTECTED_PATHS).authenticated().anyRequest().permitAll())
        .requestCache(cache -> cache.requestCache(requestCache))
        // Registered before form login, so these win over the entry point form login adds.
        .exceptionHandling(handling ->
            handling
                .defaultAuthenticationEntryPointFor(new ApiAuthenticationEntryPoint(), api)
                .defaultAuthenticationEntryPointFor(forwardToSignOn, AnyRequestMatcher.INSTANCE))
        .formLogin(form ->
            form.loginPage(SignOnUrls.SIGNON_SCREEN)
                .loginProcessingUrl("/j_signon_check")
                .usernameParameter("j_username")
                .passwordParameter("j_password")
                .failureUrl("/signon_error.screen")
                .successHandler(new SignOnSuccessHandler(events, bpSignonCookie, requestCache)))
        .sessionManagement(
            session -> session.sessionFixation(fixation -> fixation.changeSessionId()))
        .csrf(Customizer.withDefaults())
        .build();
  }

  static boolean isApi(String requestUri, String contextPath) {
    return requestUri.substring(contextPath.length()).startsWith(API_PREFIX);
  }
}
