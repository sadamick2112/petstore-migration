package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/** NFR-23: data is written with {@code th:text} only; never {@code th:utext} or {@code [(...)]}. */
class TemplateScanTests {

  @Test
  void templatesExistAndNeverWriteUnescapedText() throws IOException {
    Resource[] templates =
        new PathMatchingResourcePatternResolver().getResources("classpath*:templates/**/*.html");

    assertThat(templates).isNotEmpty();
    for (Resource template : templates) {
      String source = template.getContentAsString(StandardCharsets.UTF_8);
      assertThat(source)
          .as(template.getDescription())
          .doesNotContain("th:utext")
          .doesNotContain("data-th-utext")
          .doesNotContain("[(");
    }
  }
}
