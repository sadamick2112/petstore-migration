package com.example.petstore;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

/**
 * The application context starts under the {@code prod} profile when the environment supplies
 * {@code PETSTORE_CARD_KEY} and {@code PETSTORE_DB_URL} (design-spec §11). The values here are test
 * values, not secrets.
 */
@SpringBootTest(
    properties = {
      "PETSTORE_CARD_KEY=QUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUE=",
      "PETSTORE_DB_URL=jdbc:h2:mem:petstore-prod-check"
    })
@ActiveProfiles("prod")
class ProdProfileContextTests {

  private final Environment env;

  ProdProfileContextTests(Environment env) {
    this.env = env;
  }

  @Test
  void prodProfileReadsSecretsAndDatabaseFromTheEnvironment() {
    assertThat(env.getProperty("petstore.card-key"))
        .isEqualTo("QUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUE=");
    assertThat(env.getProperty("spring.datasource.url"))
        .isEqualTo("jdbc:h2:mem:petstore-prod-check");
  }

  @Test
  void prodProfileValuesApply() {
    assertThat(env.getProperty("server.servlet.context-path")).isEqualTo("/petstore");
    assertThat(env.getProperty("petstore.demo-prefill", Boolean.class)).isFalse();
    assertThat(env.getProperty("spring.flyway.locations")).isEqualTo("classpath:db/migration");
    assertThat(env.getProperty("spring.flyway.clean-disabled", Boolean.class)).isTrue();
    assertThat(env.getProperty("server.servlet.session.cookie.secure", Boolean.class)).isTrue();
    assertThat(env.getProperty("server.forward-headers-strategy")).isEqualTo("framework");
  }
}
