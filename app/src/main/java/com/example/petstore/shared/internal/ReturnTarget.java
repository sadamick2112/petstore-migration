package com.example.petstore.shared.internal;

import com.example.petstore.shared.ScreenPaths;
import java.net.URI;
import java.net.URISyntaxException;

/**
 * Where {@code changelocale.do} sends the user (design-spec §3, ADR-0018 and addendum): the
 * referring known screen of this context with its query string, otherwise {@code main.screen}. The
 * result is always a path on this application; a host in the {@code Referer} is never used, so it
 * cannot cause an off-site redirect. Nothing is deserialized (AUD-12).
 */
final class ReturnTarget {

  private static final String MAIN = "main.screen";

  private ReturnTarget() {}

  /**
   * @param contextPath the servlet context path, {@code ""} or {@code /petstore}
   * @param referringScreen the {@code referring_screen} request parameter (a screen name with an
   *     optional query), or null
   * @param referer the {@code Referer} header, or null
   * @return a path starting with the context path, with an optional query
   */
  static String resolve(String contextPath, String referringScreen, String referer) {
    String target = fromParameter(referringScreen);
    if (target == null) {
      target = fromReferer(contextPath, referer);
    }
    return contextPath + "/" + (target == null ? MAIN : target);
  }

  private static String fromParameter(String value) {
    if (value == null || value.isEmpty()) {
      return null;
    }
    int question = value.indexOf('?');
    String name = question < 0 ? value : value.substring(0, question);
    String query = question < 0 ? null : value.substring(question + 1);
    return screenWithQuery(name, query);
  }

  private static String fromReferer(String contextPath, String referer) {
    if (referer == null || referer.isEmpty()) {
      return null;
    }
    try {
      URI uri = new URI(referer);
      String path = uri.getRawPath();
      String prefix = contextPath + "/";
      if (path == null || !path.startsWith(prefix)) {
        return null;
      }
      return screenWithQuery(path.substring(prefix.length()), uri.getRawQuery());
    } catch (URISyntaxException e) {
      return null;
    }
  }

  private static String screenWithQuery(String name, String query) {
    if (!ScreenPaths.isKnown(name)) {
      return null;
    }
    if (query == null || query.isEmpty()) {
      return name;
    }
    try {
      // Rejects spaces, control characters and anything else not valid in a URI query.
      URI.create("http://h/?" + query);
    } catch (IllegalArgumentException e) {
      return null;
    }
    return name + "?" + query;
  }
}
