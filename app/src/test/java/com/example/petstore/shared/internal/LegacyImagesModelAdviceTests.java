package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

/**
 * The {@code legacyImages} model attribute is added only under the same profiles as the image
 * override (ADR-0025 addendum 2026-12-06).
 */
class LegacyImagesModelAdviceTests {

  private final WebApplicationContextRunner runner =
      new WebApplicationContextRunner().withUserConfiguration(LegacyImagesModelAdvice.class);

  private WebApplicationContextRunner withProfiles(String profiles) {
    return runner.withPropertyValues("spring.profiles.active=" + profiles);
  }

  @Test
  void addsTheAttributeWithTheLegacyImagesAndDevProfiles() {
    withProfiles("dev,legacy-images")
        .run(ctx -> {
          assertThat(ctx).hasSingleBean(LegacyImagesModelAdvice.class);
          assertThat(ctx.getBean(LegacyImagesModelAdvice.class).legacyImages()).isTrue();
        });
  }

  @Test
  void isNotActiveWithoutBothProfiles() {
    withProfiles("dev").run(ctx -> assertThat(ctx).doesNotHaveBean(LegacyImagesModelAdvice.class));
    withProfiles("legacy-images")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(LegacyImagesModelAdvice.class));
    withProfiles("test,legacy-images")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(LegacyImagesModelAdvice.class));
  }

  @Test
  void isNeverActiveInProd() {
    withProfiles("prod,legacy-images")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(LegacyImagesModelAdvice.class));
    withProfiles("dev,prod,legacy-images")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(LegacyImagesModelAdvice.class));
  }
}
