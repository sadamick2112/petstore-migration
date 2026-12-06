package com.example.petstore.shared;

import java.util.Locale;

/**
 * The locale of the current user session (design-spec §7). Sign-on, sign-up and account update set
 * it from the profile (FR-18); {@code changelocale.do} sets it from the link (FR-15).
 */
public interface CurrentLocale {

  /** The session locale of the current request, with the one-request override applied. */
  Locale get();

  /**
   * Stores the locale in the session.
   *
   * @param code {@code en_US}, {@code ja_JP} or {@code zh_CN}; anything else (or null) stores the
   *     default locale (FR-14)
   */
  void set(String code);
}
