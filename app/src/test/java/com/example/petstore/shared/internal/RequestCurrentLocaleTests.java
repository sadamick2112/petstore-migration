package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** {@code CurrentLocale} over the current request (design-spec §3 sign-on, FR-18). */
class RequestCurrentLocaleTests {

  private final LocaleSettings settings =
      new LocaleSettings(List.of("en_US", "ja_JP", "zh_CN"), "en_US");
  private final RequestCurrentLocale current =
      new RequestCurrentLocale(new PetstoreLocaleResolver(settings), settings);
  private final MockHttpServletRequest request = new MockHttpServletRequest();

  @BeforeEach
  void bindRequest() {
    RequestContextHolder.setRequestAttributes(
        new ServletRequestAttributes(request, new MockHttpServletResponse()));
  }

  @AfterEach
  void unbindRequest() {
    RequestContextHolder.resetRequestAttributes();
  }

  @Test
  void setStoresTheLocaleInTheSession() {
    current.set("ja_JP");

    assertThat(current.get()).isEqualTo(Locale.JAPAN);
    assertThat(request.getSession(false)).isNotNull();
  }

  @Test
  void anUnknownCodeBecomesTheDefault() {
    current.set("ja_JP");
    current.set("fr_FR");

    assertThat(current.get()).isEqualTo(Locale.US);
  }

  @Test
  void aNullCodeBecomesTheDefault() {
    current.set("zh_CN");
    current.set(null);

    assertThat(current.get()).isEqualTo(Locale.US);
  }

  @Test
  void failsOutsideARequest() {
    RequestContextHolder.resetRequestAttributes();

    assertThatThrownBy(() -> current.set("ja_JP")).isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(current::get).isInstanceOf(IllegalStateException.class);
  }
}
