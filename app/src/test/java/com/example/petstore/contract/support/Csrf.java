package com.example.petstore.contract.support;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import org.springframework.test.web.servlet.MvcResult;

/**
 * The CSRF token as a browser gets it: from the hidden {@value #PARAMETER} input of a rendered form
 * (design-spec §9, ADR-0011). The token is bound to the HTTP session, so send it back with the same
 * {@code MockHttpSession}, as the {@value #PARAMETER} parameter or the {@value #HEADER} header.
 */
public final class Csrf {

  /** Spring Security's default form parameter name. */
  public static final String PARAMETER = "_csrf";

  /** design-spec §9: the header the API accepts. */
  public static final String HEADER = "X-CSRF-TOKEN";

  private Csrf() {}

  /** The value of the first {@code <input name="_csrf">}. Fails if there is none. */
  public static String tokenIn(String html) {
    return HtmlTags.startTags(html).stream()
        .filter(tag -> tag.name().equals("input"))
        .filter(tag -> tag.attribute("name").filter(PARAMETER::equals).isPresent())
        .map(tag -> tag.attribute("value").orElse(""))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No <input name=\"" + PARAMETER + "\"> in page"));
  }

  /** The token in a MockMvc response body, read as UTF-8. */
  public static String tokenIn(MvcResult result) throws UnsupportedEncodingException {
    return tokenIn(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
  }
}
