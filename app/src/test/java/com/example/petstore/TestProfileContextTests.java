package com.example.petstore;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

/** The application context starts under the {@code test} profile with design-spec §11 values. */
@SpringBootTest
@ActiveProfiles("test")
class TestProfileContextTests {

  private final Environment env;

  TestProfileContextTests(Environment env) {
    this.env = env;
  }

  @Test
  void sharedDefaultsApply() {
    assertThat(env.getProperty("server.servlet.context-path")).isEqualTo("/petstore");
    assertThat(env.getProperty("server.servlet.session.timeout")).isEqualTo("15m");
    assertThat(env.getProperty("server.servlet.encoding.charset")).isEqualTo("UTF-8");
    assertThat(env.getProperty("server.servlet.encoding.force", Boolean.class)).isTrue();
    assertThat(env.getProperty("petstore.locales")).isEqualTo("en_US,ja_JP,zh_CN");
    assertThat(env.getProperty("petstore.default-locale")).isEqualTo("en_US");
    assertThat(env.getProperty("petstore.time-zone")).isEqualTo("UTC");
    assertThat(env.getProperty("spring.jpa.open-in-view", Boolean.class)).isFalse();
  }

  @Test
  void testProfileValuesApply() {
    assertThat(env.getProperty("petstore.demo-prefill", Boolean.class)).isTrue();
    assertThat(env.getProperty("spring.datasource.url")).startsWith("jdbc:h2:mem:");
    assertThat(env.getProperty("spring.flyway.locations"))
        .isEqualTo("classpath:db/migration,classpath:db/seed");
    assertThat(env.getProperty("spring.flyway.clean-disabled", Boolean.class)).isFalse();
  }
}
