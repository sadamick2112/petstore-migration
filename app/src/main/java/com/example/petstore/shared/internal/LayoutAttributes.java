package com.example.petstore.shared.internal;

import java.util.List;
import java.util.Map;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The model attributes the layout fragments read (design-spec §1): {@code signedOn} from Spring
 * Security's context (the library, not the {@code signon} module) and the locale links.
 */
final class LayoutAttributes {

  static final List<LocaleLink> LOCALE_LINKS =
      List.of(
          new LocaleLink("en_US", "images/us_flag.gif", "banner.locale_en_alt"),
          new LocaleLink("ja_JP", "images/ja_flag.gif", "banner.locale_ja_alt"),
          new LocaleLink("zh_CN", "images/zh_flag.gif", "banner.locale_zh_alt"));

  private LayoutAttributes() {}

  static boolean signedOn() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    return authentication != null
        && authentication.isAuthenticated()
        && !(authentication instanceof AnonymousAuthenticationToken);
  }

  /** The attributes as a map, for handlers that build their own model. */
  static Map<String, Object> asMap() {
    return Map.of("signedOn", signedOn(), "localeLinks", LOCALE_LINKS);
  }

  static void addTo(Map<String, Object> model) {
    model.putAll(asMap());
  }
}
