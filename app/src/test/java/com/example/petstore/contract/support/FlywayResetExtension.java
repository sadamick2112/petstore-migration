package com.example.petstore.contract.support;

import com.example.petstore.order.PurchaseOrderOutbox;
import java.time.Duration;
import org.awaitility.Awaitility;
import org.awaitility.core.ConditionTimeoutException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.modulith.events.core.EventPublicationRegistry;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * Gives each {@code @SpringBootTest} class on the {@code test} profile a known database: Flyway
 * {@code clean} + {@code migrate} (schema and seed), then clears the purchase-order outbox if the
 * context has one (design-spec §5, §13; ADR-0022).
 *
 * <p>It runs for <b>every</b> such class, contract or not, because all cached test contexts share
 * the in-memory database {@code jdbc:h2:mem:petstore} (T-CT-BASE criterion 4). It is registered
 * globally through {@code META-INF/services/org.junit.jupiter.api.extension.Extension} and {@code
 * junit.jupiter.extensions.autodetection.*} in {@code junit-platform.properties}; do not add it
 * with {@code @ExtendWith}. {@code @Nested} classes share their enclosing class's state and are not
 * reset again.
 */
public final class FlywayResetExtension implements BeforeAllCallback {

  static final String TEST_PROFILE = "test";

  /** How long the reset waits for in-flight order hand-offs. */
  public static final Duration HAND_OFF_TIMEOUT = Duration.ofSeconds(10);

  private static final Logger LOG = LoggerFactory.getLogger(FlywayResetExtension.class);

  @Override
  public void beforeAll(ExtensionContext extensionContext) {
    Class<?> testClass = extensionContext.getRequiredTestClass();
    if (appliesTo(testClass) && reset(SpringExtension.getApplicationContext(extensionContext))) {
      LOG.info("Reset database (Flyway clean + migrate) and outbox before {}", testClass.getName());
    }
  }

  /** True for a top-level class that is, or inherits, {@code @SpringBootTest}. */
  public static boolean appliesTo(Class<?> testClass) {
    return !testClass.isAnnotationPresent(Nested.class)
        && AnnotatedElementUtils.hasAnnotation(testClass, SpringBootTest.class);
  }

  /** Resets with the default hand-off wait, {@link #HAND_OFF_TIMEOUT}. */
  public static boolean reset(ApplicationContext context) {
    return reset(context, HAND_OFF_TIMEOUT);
  }

  /**
   * Resets the context's database and outbox if the {@code test} profile is active. When the
   * context has a purchase-order outbox, it first waits until the event publication registry holds
   * no incomplete publication, so an asynchronous hand-off from the previous class cannot land
   * after the reset (contract review finding S2; design-spec §5).
   *
   * @return whether a reset ran
   * @throws IllegalStateException if the {@code test} profile is active but there is no Flyway
   *     bean, or if hand-offs are still incomplete after {@code handOffTimeout}
   */
  public static boolean reset(ApplicationContext context, Duration handOffTimeout) {
    if (!context.getEnvironment().matchesProfiles(TEST_PROFILE)) {
      return false;
    }
    Flyway flyway = context.getBeanProvider(Flyway.class).getIfAvailable();
    if (flyway == null) {
      throw new IllegalStateException(
          "No Flyway bean in a test-profile context: the shared database cannot be reset");
    }
    if (context.getBeanProvider(PurchaseOrderOutbox.class).getIfAvailable() != null) {
      context
          .getBeanProvider(EventPublicationRegistry.class)
          .ifAvailable(registry -> awaitHandOffs(registry, handOffTimeout));
    }
    flyway.clean();
    flyway.migrate();
    context.getBeanProvider(PurchaseOrderOutbox.class).ifAvailable(PurchaseOrderOutbox::clear);
    return true;
  }

  private static void awaitHandOffs(EventPublicationRegistry registry, Duration timeout) {
    try {
      Awaitility.await("no incomplete event publications")
          .atMost(timeout)
          .pollDelay(Duration.ZERO)
          .pollInterval(Duration.ofMillis(25))
          .until(() -> registry.findIncompletePublications().isEmpty());
    } catch (ConditionTimeoutException e) {
      throw new IllegalStateException(
          "Order hand-offs still incomplete after "
              + timeout
              + ": "
              + registry.findIncompletePublications().size()
              + " publication(s); the database is not reset",
          e);
    }
  }
}
