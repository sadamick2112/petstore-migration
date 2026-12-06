package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** Session locale with a one-request override (FR-14, FR-17; design-spec §7, ADR-0018). */
class PetstoreLocaleResolverTests {

  private final PetstoreLocaleResolver resolver =
      new PetstoreLocaleResolver(new LocaleSettings(List.of("en_US", "ja_JP", "zh_CN"), "en_US"));
  private final MockHttpServletRequest request = new MockHttpServletRequest();
  private final MockHttpServletResponse response = new MockHttpServletResponse();

  @Test
  void aNewSessionIsEnUsAndNoSessionIsCreatedToFindOut() {
    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.US);
    assertThat(request.getSession(false)).isNull();
  }

  @Test
  void setLocaleKeepsTheLocaleInTheSession() {
    resolver.setLocale(request, response, Locale.JAPAN);

    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.JAPAN);
  }

  @Test
  void anUnsupportedLocaleIsStoredAsTheDefault() {
    resolver.setLocale(request, response, Locale.JAPAN);
    resolver.setLocale(request, response, Locale.FRANCE);

    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.US);
  }

  @Test
  void aNullLocaleResetsToTheDefault() {
    resolver.setLocale(request, response, Locale.JAPAN);
    resolver.setLocale(request, response, null);

    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.US);
  }

  @Test
  void theLocaleParameterOverridesForThatRequestOnly() {
    resolver.setLocale(request, response, Locale.JAPAN);

    MockHttpServletRequest second = new MockHttpServletRequest();
    second.setSession(request.getSession());
    second.setParameter("locale", "zh_CN");

    assertThat(resolver.resolveLocale(second)).isEqualTo(Locale.of("zh", "CN"));
    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.JAPAN);
  }

  @Test
  void anUnknownLocaleParameterFallsBackToTheDefault() {
    resolver.setLocale(request, response, Locale.JAPAN);
    request.setParameter("locale", "fr_FR");

    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.US);
  }

  @Test
  void theAcceptLanguageHeaderIsIgnored() {
    request.addPreferredLocale(Locale.JAPAN);

    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.US);
  }

  @Test
  void aForeignSessionValueIsIgnored() {
    request.getSession().setAttribute(PetstoreLocaleResolver.SESSION_ATTRIBUTE, "ja_JP");

    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.US);
  }
}
