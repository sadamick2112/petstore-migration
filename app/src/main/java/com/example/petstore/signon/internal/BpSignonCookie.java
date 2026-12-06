package com.example.petstore.signon.internal;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.http.ResponseCookie;

/**
 * The "remember my user name" cookie (FR-29, FR-30, ADR-0014): legacy name and 31-day lifetime, now
 * URL-encoded, HttpOnly and SameSite=Lax, and Secure when configured (prod). It only pre-fills the
 * user name and never authenticates anyone.
 */
class BpSignonCookie {

  static final String NAME = "bp_signon";

  private static final Duration LIFETIME = Duration.ofDays(31);

  private final boolean secure;

  BpSignonCookie(boolean secure) {
    this.secure = secure;
  }

  ResponseCookie remember(String username) {
    return base(URLEncoder.encode(username, StandardCharsets.UTF_8).replace("+", "%20"))
        .maxAge(LIFETIME)
        .build();
  }

  /** Legacy re-sends the cookie with max age 0 when the box is not ticked (FR-29). */
  ResponseCookie forget() {
    return base("").maxAge(Duration.ZERO).build();
  }

  /** The decoded user name from the cookie value; null if there is none or it is malformed. */
  static String read(String value) {
    if (value == null || value.isEmpty()) {
      return null;
    }
    try {
      return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  private ResponseCookie.ResponseCookieBuilder base(String value) {
    return ResponseCookie.from(NAME, value).httpOnly(true).secure(secure).sameSite("Lax");
  }
}
