package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * {@code application.yml} makes {@code dev} the default profile (ADR-0028): with none set, the
 * labeled demo card key is there and the dev database and seed are used; any explicit profile turns
 * the default off.
 */
class DefaultProfileTests {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer());

  @Test
  void withNoProfileTheAppRunsAsDev() {
    runner.run(context -> {
      var env = context.getEnvironment();

      assertThat(env.getActiveProfiles()).isEmpty();
      assertThat(env.getDefaultProfiles()).containsExactly("dev");
      assertThat(env.getProperty("petstore.card-key")).isNotBlank();
      assertThat(env.getProperty("spring.datasource.url"))
          .isEqualTo("jdbc:h2:file:./data/petstore");
      assertThat(env.getProperty("spring.flyway.locations")).contains("classpath:db/seed");
    });
  }

  @Test
  void anExplicitProfileTurnsTheDefaultOff() {
    runner
        .withPropertyValues("spring.profiles.active=test")
        .run(context -> {
          var env = context.getEnvironment();

          assertThat(env.getActiveProfiles()).containsExactly("test");
          assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:h2:mem:petstore");
        });
  }
}
