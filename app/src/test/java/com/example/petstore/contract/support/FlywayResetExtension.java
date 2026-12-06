package com.example.petstore.contract.support;

import com.example.petstore.order.PurchaseOrderOutbox;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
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

  /**
   * Resets the context's database and outbox if the {@code test} profile is active.
   *
   * @return whether a reset ran
   * @throws IllegalStateException if the {@code test} profile is active but there is no Flyway
   *     bean, so the shared database cannot be reset
   */
  public static boolean reset(ApplicationContext context) {
    if (!context.getEnvironment().matchesProfiles(TEST_PROFILE)) {
      return false;
    }
    Flyway flyway = context.getBeanProvider(Flyway.class).getIfAvailable();
    if (flyway == null) {
      throw new IllegalStateException(
          "No Flyway bean in a test-profile context: the shared database cannot be reset");
    }
    flyway.clean();
    flyway.migrate();
    context.getBeanProvider(PurchaseOrderOutbox.class).ifAvailable(PurchaseOrderOutbox::clear);
    return true;
  }
}
