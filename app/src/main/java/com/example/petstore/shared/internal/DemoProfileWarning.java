package com.example.petstore.shared.internal;

import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Warns once at startup when no profile is set and the app falls back to {@code dev} (ADR-0028): it
 * then runs with the demo catalog, demo accounts and the demo card key, which must never happen in
 * production.
 */
@Component
class DemoProfileWarning implements SmartInitializingSingleton {

  private static final Logger LOG = LoggerFactory.getLogger(DemoProfileWarning.class);

  private final Environment environment;

  DemoProfileWarning(Environment environment) {
    this.environment = environment;
  }

  @Override
  public void afterSingletonsInstantiated() {
    if (environment.getActiveProfiles().length == 0
        && Arrays.asList(environment.getDefaultProfiles()).contains("dev")) {
      LOG.warn(
          "No profile set: running with the dev profile (demo catalog, demo accounts, demo card key)."
              + " Never run like this in production; use --spring.profiles.active=prod.");
    }
  }
}
