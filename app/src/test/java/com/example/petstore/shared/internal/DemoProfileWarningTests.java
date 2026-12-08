package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.env.MockEnvironment;

/**
 * With no profile set the app runs as {@code dev} (ADR-0028); it then warns once that it runs with
 * demo data and that production needs {@code prod}. An explicit profile means no warning.
 */
@ExtendWith(OutputCaptureExtension.class)
class DemoProfileWarningTests {

  private static final String WARNING = "No profile set: running with the dev profile";

  private static MockEnvironment environment(String... activeProfiles) {
    MockEnvironment environment = new MockEnvironment();
    environment.setDefaultProfiles("dev");
    environment.setActiveProfiles(activeProfiles);
    return environment;
  }

  @Test
  void warnsWhenTheDefaultDevProfileIsInUse(CapturedOutput output) {
    new DemoProfileWarning(environment()).afterSingletonsInstantiated();

    assertThat(output).contains("WARN", WARNING, "demo card key", "--spring.profiles.active=prod");
  }

  @Test
  void staysQuietWhenDevIsSetExplicitly(CapturedOutput output) {
    new DemoProfileWarning(environment("dev")).afterSingletonsInstantiated();

    assertThat(output).doesNotContain(WARNING);
  }

  @Test
  void staysQuietForTestAndProd(CapturedOutput output) {
    new DemoProfileWarning(environment("test")).afterSingletonsInstantiated();
    new DemoProfileWarning(environment("prod")).afterSingletonsInstantiated();

    assertThat(output).doesNotContain(WARNING);
  }

  @Test
  void staysQuietWhenTheDefaultIsNotDev(CapturedOutput output) {
    MockEnvironment environment = new MockEnvironment();
    environment.setDefaultProfiles("default");

    new DemoProfileWarning(environment).afterSingletonsInstantiated();

    assertThat(output).doesNotContain(WARNING);
  }
}
