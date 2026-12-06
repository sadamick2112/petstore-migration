package com.example.petstore.contract.support;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Reads the prices of a rendered page: every element with {@code data-amount} and {@code
 * data-currency} (design-spec §7: "Contract tests assert data-amount and data-currency only").
 */
public final class Prices {

  private Prices() {}

  /** The prices in document order. Fails if an element has {@code data-amount} only. */
  public static List<Price> in(String html) {
    return HtmlTags.startTags(html).stream()
        .filter(tag -> tag.has("data-amount"))
        .map(tag ->
            new Price(
                tag.attribute("data-amount").orElseThrow(),
                tag.attribute("data-currency")
                    .orElseThrow(() ->
                        new AssertionError(
                            "<" + tag.name() + "> has data-amount but no data-currency"))))
        .toList();
  }

  /** The prices of a MockMvc response body, read as UTF-8. */
  public static List<Price> in(MvcResult result) throws UnsupportedEncodingException {
    return in(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
  }
}
