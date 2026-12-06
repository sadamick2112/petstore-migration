package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;

/**
 * Guards on the local-only image override: only together with {@code dev}, never with {@code prod},
 * and fail fast on a bad path (ADR-0025 addenda; review question 2).
 */
class LegacyImagesConfigTests {

  private final WebApplicationContextRunner runner =
      new WebApplicationContextRunner().withUserConfiguration(LegacyImagesConfig.class);

  private final String fixture = fixtureFolder();

  /**
   * The fixture folder from the test classpath, so the test does not depend on the working
   * directory.
   */
  static String fixtureFolder() {
    try {
      return new ClassPathResource("legacy-images-fixture").getFile().getAbsolutePath();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private WebApplicationContextRunner withProfiles(String profiles) {
    return runner.withPropertyValues(
        "spring.profiles.active=" + profiles, "petstore.legacy-images-dir=" + fixture);
  }

  @Test
  void isActiveWithTheLegacyImagesAndDevProfiles() {
    withProfiles("dev,legacy-images")
        .run(ctx -> assertThat(ctx).hasSingleBean(LegacyImagesConfig.class));
  }

  @Test
  void isNotActiveWithoutTheLegacyImagesProfile() {
    withProfiles("dev").run(ctx -> assertThat(ctx).doesNotHaveBean(LegacyImagesConfig.class));
  }

  @Test
  void isNotActiveWithoutDev() {
    withProfiles("legacy-images")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(LegacyImagesConfig.class));
    withProfiles("test,legacy-images")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(LegacyImagesConfig.class));
  }

  @Test
  void isNeverActiveInProd() {
    withProfiles("prod,legacy-images")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(LegacyImagesConfig.class));
    withProfiles("dev,prod,legacy-images")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(LegacyImagesConfig.class));
  }

  @Test
  void failsFastWhenTheFolderDoesNotExist() {
    runner
        .withPropertyValues(
            "spring.profiles.active=dev,legacy-images", "petstore.legacy-images-dir=no/such/folder")
        .run(ctx ->
            assertThat(ctx)
                .hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining("petstore.legacy-images-dir")
                .hasMessageContaining("no/such/folder"));
  }
}
