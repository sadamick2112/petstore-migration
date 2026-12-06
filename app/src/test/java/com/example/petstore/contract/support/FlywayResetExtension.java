package com.example.petstore.contract.support;

import com.example.petstore.order.PurchaseOrderOutbox;
import java.time.Duration;
import java.util.stream.Collectors;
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
import org.springframework.modulith.events.core.PublicationTargetIdentifier;
import org.springframework.modulith.events.core.TargetEventPublication;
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
    if (appliesTo(testClass)
        && reset(
            SpringExtension.getApplicationContext(extensionContext),
            HAND_OFF_TIMEOUT,
            testClass.getName())) {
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
    return reset(context, handOffTimeout, null);
  }

  /**
   * As {@link #reset(ApplicationContext, Duration)}; {@code testClass} (may be null) is named in
   * the failure message, so the first failing class shows the root cause.
   */
  public static boolean reset(
      ApplicationContext context, Duration handOffTimeout, String testClass) {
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
          .ifAvailable(registry -> awaitHandOffs(registry, handOffTimeout, testClass));
    }
    flyway.clean();
    flyway.migrate();
    context.getBeanProvider(PurchaseOrderOutbox.class).ifAvailable(PurchaseOrderOutbox::clear);
    return true;
  }

  private static void awaitHandOffs(
      EventPublicationRegistry registry, Duration timeout, String testClass) {
    try {
      Awaitility.await("no incomplete event publications")
          .atMost(timeout)
          .pollDelay(Duration.ZERO)
          .pollInterval(Duration.ofMillis(25))
          .until(() -> registry.findIncompletePublications().isEmpty());
    } catch (ConditionTimeoutException e) {
      // Identifiers only: the event's contents (addresses, card) never go into a message.
      String stuck =
          registry.findIncompletePublications().stream()
              .map(FlywayResetExtension::describe)
              .collect(Collectors.joining("; "));
      throw new IllegalStateException(
          "Order hand-offs still incomplete after "
              + timeout
              + " before "
              + (testClass == null ? "the reset" : testClass)
              + ", so the database is not reset: "
              + stuck,
          e);
    }
  }

  private static String describe(TargetEventPublication publication) {
    Object event = publication.getEvent();
    PublicationTargetIdentifier target = publication.getTargetIdentifier();
    return publication.getIdentifier()
        + " "
        + (event == null ? "?" : event.getClass().getSimpleName())
        + " -> "
        + (target == null ? "?" : target.getValue());
  }
}
