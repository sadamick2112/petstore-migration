package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

/** Guards on the local-only image override: never in {@code prod}, and fail fast on a bad path. */
class LegacyImagesConfigTests {

  private final WebApplicationContextRunner runner =
      new WebApplicationContextRunner().withUserConfiguration(LegacyImagesConfig.class);

  @Test
  void isActiveOnlyWithTheLegacyImagesProfile() {
    runner
        .withPropertyValues(
            "spring.profiles.active=dev",
            "petstore.legacy-images-dir=src/test/resources/legacy-images-fixture")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(LegacyImagesConfig.class));
    runner
        .withPropertyValues(
            "spring.profiles.active=dev,legacy-images",
            "petstore.legacy-images-dir=src/test/resources/legacy-images-fixture")
        .run(ctx -> assertThat(ctx).hasSingleBean(LegacyImagesConfig.class));
  }

  @Test
  void isNeverActiveInProd() {
    runner
        .withPropertyValues(
            "spring.profiles.active=prod,legacy-images",
            "petstore.legacy-images-dir=src/test/resources/legacy-images-fixture")
        .run(ctx -> assertThat(ctx).doesNotHaveBean(LegacyImagesConfig.class));
  }

  @Test
  void failsFastWhenTheFolderDoesNotExist() {
    runner
        .withPropertyValues(
            "spring.profiles.active=legacy-images", "petstore.legacy-images-dir=no/such/folder")
        .run(ctx ->
            assertThat(ctx)
                .hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining("petstore.legacy-images-dir")
                .hasMessageContaining("no/such/folder"));
  }
}
