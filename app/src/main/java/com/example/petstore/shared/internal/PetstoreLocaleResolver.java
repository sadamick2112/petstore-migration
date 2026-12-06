package com.example.petstore.shared.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Locale;
import org.springframework.lang.Nullable;
import org.springframework.web.servlet.LocaleResolver;

/**
 * Session-based locale with a one-request override (design-spec §7, FR-14, FR-17). A {@code
 * LocaleChangeInterceptor} is not used because it would make {@code ?locale=} stick. The browser's
 * {@code Accept-Language} is ignored, as in legacy.
 */
class PetstoreLocaleResolver implements LocaleResolver {

  static final String SESSION_ATTRIBUTE = PetstoreLocaleResolver.class.getName() + ".LOCALE";

  private final LocaleSettings settings;

  PetstoreLocaleResolver(LocaleSettings settings) {
    this.settings = settings;
  }

  @Override
  public Locale resolveLocale(HttpServletRequest request) {
    String override = request.getParameter("locale");
    if (override != null) {
      return settings.parseOrDefault(override);
    }
    HttpSession session = request.getSession(false);
    if (session != null
        && session.getAttribute(SESSION_ATTRIBUTE) instanceof Locale stored
        && settings.supports(stored)) {
      return stored;
    }
    return settings.defaultAsLocale();
  }

  @Override
  public void setLocale(
      HttpServletRequest request, @Nullable HttpServletResponse response, @Nullable Locale locale) {
    Locale value = settings.supports(locale) ? locale : settings.defaultAsLocale();
    request.getSession().setAttribute(SESSION_ATTRIBUTE, value);
  }
}
