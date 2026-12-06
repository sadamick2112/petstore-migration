package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.contract.support.Pages;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

/** Checking that a response is UTF-8 HTML (FR-20 per slice, contract review Q4). */
class PageUtf8Tests {

  private static MockHttpServletResponse response(String contentType, String body, String charset)
      throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();
    response.setHeader("Content-Type", contentType);
    response.getOutputStream().write(body.getBytes(charset));
    return response;
  }

  @Test
  void returnsTheBodyDecodedAsUtf8() throws Exception {
    MockHttpServletResponse response =
        response("text/html;charset=UTF-8", "<p>カート</p>", StandardCharsets.UTF_8.name());

    assertThat(Pages.utf8Html(response)).isEqualTo("<p>カート</p>");
  }

  @Test
  void failsForAnotherCharsetOrType() throws Exception {
    assertThatThrownBy(
            () -> Pages.utf8Html(response("text/html;charset=ISO-8859-1", "x", "ISO-8859-1")))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("ISO-8859-1");
    assertThatThrownBy(() -> Pages.utf8Html(response("text/*;charset=UTF-8", "x", "UTF-8")))
        .isInstanceOf(AssertionError.class);
    assertThatThrownBy(() -> Pages.utf8Html(response("text/html", "x", "UTF-8")))
        .isInstanceOf(AssertionError.class);
    assertThatThrownBy(
            () -> Pages.utf8Html(response("application/json;charset=UTF-8", "{}", "UTF-8")))
        .isInstanceOf(AssertionError.class);
  }
}
