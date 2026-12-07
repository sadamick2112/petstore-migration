package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Without {@code legacy-images}, {@code main.screen} draws the original SVG map (ADR-0025). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DefaultHomeMapTests {

  private final MockMvc mvc;

  DefaultHomeMapTests(MockMvc mvc) {
    this.mvc = mvc;
  }

  @Test
  void drawsTheSvgMapAndNoImageMap() throws Exception {
    String html = mvc.perform(get("/main.screen")).andReturn().getResponse().getContentAsString();

    assertThat(html).contains("<svg");
    assertThat(Pattern.compile("<a\\b[^>]*category\\.screen").matcher(html).results().count())
        .as("SVG category links plus the five sidebar links")
        .isEqualTo(10);
    assertThat(html).doesNotContain("<map", "usemap", "splash.gif");
  }
}
