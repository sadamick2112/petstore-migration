package com.example.petstore.shared.internal;

import com.example.petstore.shared.CurrentLocale;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Locale;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** {@link CurrentLocale} over the request being processed on this thread. */
class RequestCurrentLocale implements CurrentLocale {

  private final PetstoreLocaleResolver resolver;
  private final LocaleSettings settings;

  RequestCurrentLocale(PetstoreLocaleResolver resolver, LocaleSettings settings) {
    this.resolver = resolver;
    this.settings = settings;
  }

  @Override
  public Locale get() {
    return resolver.resolveLocale(currentRequest());
  }

  @Override
  public void set(String code) {
    resolver.setLocale(currentRequest(), null, settings.parseOrDefault(code));
  }

  private static HttpServletRequest currentRequest() {
    RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
    if (attributes instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest();
    }
    throw new IllegalStateException("No web request is bound to this thread");
  }
}
