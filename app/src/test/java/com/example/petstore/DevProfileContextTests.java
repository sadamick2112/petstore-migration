package com.example.petstore;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

/**
 * The application context starts under the {@code dev} profile with design-spec §11 values. The dev
 * file database is swapped for an in-memory one so the test leaves no files behind; the configured
 * file URL is checked from the profile file itself.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:petstore-dev-check")
@ActiveProfiles("dev")
class DevProfileContextTests {

  private final Environment env;

  DevProfileContextTests(Environment env) {
    this.env = env;
  }

  @Test
  void devProfileValuesApply() {
    assertThat(env.getProperty("server.servlet.context-path")).isEqualTo("/petstore");
    assertThat(env.getProperty("petstore.demo-prefill", Boolean.class)).isTrue();
    assertThat(env.getProperty("spring.flyway.locations"))
        .isEqualTo("classpath:db/migration,classpath:db/seed");
    assertThat(env.getProperty("spring.flyway.clean-disabled", Boolean.class)).isTrue();
  }

  @Test
  void devProfileFileConfiguresTheFileDatabase() throws Exception {
    var source =
        new YamlPropertySourceLoader()
            .load("dev", new ClassPathResource("application-dev.yml"))
            .getFirst();
    assertThat(source.getProperty("spring.datasource.url"))
        .hasToString("jdbc:h2:file:./data/petstore");
  }
}
