package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.example.petstore.contract.support.FlywayResetExtension;
import com.example.petstore.order.PlacedOrderDocument;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.ServiceLoader;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.Extension;
import org.mockito.InOrder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

/** Unit tests for the Flyway reset extension (T-CT-BASE criteria 1 and 4). */
class FlywayResetExtensionTests {

  @SpringBootTest
  static class ABootTest {
    @Nested
    class ANestedClass {}
  }

  abstract static class ABootBase extends ABootTest {}

  static class ASubclassOfABootBase extends ABootBase {}

  static class NotSpringBoot {}

  /** An outbox that only counts how often it was cleared. */
  static final class CountingOutbox implements PurchaseOrderOutbox {
    private final List<PlacedOrderDocument> documents = new ArrayList<>();
    private int clears;

    @Override
    public void record(String orderId, String xml) {
      documents.add(new PlacedOrderDocument(orderId, xml));
    }

    @Override
    public List<PlacedOrderDocument> all() {
      return List.copyOf(documents);
    }

    @Override
    public void clear() {
      clears++;
      documents.clear();
    }
  }

  private static GenericApplicationContext context(String profile, Object... beans) {
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles(profile);
    GenericApplicationContext context = new GenericApplicationContext();
    context.setEnvironment(environment);
    for (Object bean : beans) {
      registerBean(context, bean);
    }
    context.refresh();
    return context;
  }

  private static <T> void registerBean(GenericApplicationContext context, T bean) {
    @SuppressWarnings("unchecked")
    Class<T> type = (Class<T>) (bean instanceof Flyway ? Flyway.class : bean.getClass());
    context.registerBean(type, () -> bean);
  }

  @Test
  void appliesToTopLevelSpringBootTestClassesIncludingSubclasses() {
    assertThat(FlywayResetExtension.appliesTo(ABootTest.class)).isTrue();
    assertThat(FlywayResetExtension.appliesTo(ASubclassOfABootBase.class)).isTrue();
  }

  @Test
  void doesNotApplyToOtherClassesOrToNestedClasses() {
    assertThat(FlywayResetExtension.appliesTo(NotSpringBoot.class)).isFalse();
    assertThat(FlywayResetExtension.appliesTo(ABootTest.ANestedClass.class)).isFalse();
  }

  @Test
  void onTheTestProfileCleansThenMigratesThenClearsTheOutbox() {
    Flyway flyway = mock(Flyway.class);
    CountingOutbox outbox = new CountingOutbox();
    outbox.record("10010", "<PurchaseOrder/>");

    try (GenericApplicationContext context = context("test", flyway, outbox)) {
      assertThat(FlywayResetExtension.reset(context)).isTrue();
    }

    InOrder order = inOrder(flyway);
    order.verify(flyway).clean();
    order.verify(flyway).migrate();
    assertThat(outbox.clears).isEqualTo(1);
    assertThat(outbox.all()).isEmpty();
  }

  @Test
  void onTheTestProfileWorksWithoutAnOutboxBean() {
    Flyway flyway = mock(Flyway.class);

    try (GenericApplicationContext context = context("test", flyway)) {
      assertThat(FlywayResetExtension.reset(context)).isTrue();
    }

    InOrder order = inOrder(flyway);
    order.verify(flyway).clean();
    order.verify(flyway).migrate();
  }

  @Test
  void onOtherProfilesTouchesNothing() {
    Flyway flyway = mock(Flyway.class);
    CountingOutbox outbox = new CountingOutbox();

    try (GenericApplicationContext context = context("dev", flyway, outbox)) {
      assertThat(FlywayResetExtension.reset(context)).isFalse();
    }

    verifyNoInteractions(flyway);
    assertThat(outbox.clears).isZero();
  }

  @Test
  void onTheTestProfileFailsWithoutFlyway() {
    try (GenericApplicationContext context = context("test")) {
      assertThatIllegalStateException()
          .isThrownBy(() -> FlywayResetExtension.reset(context))
          .withMessageContaining("Flyway");
    }
  }

  @Test
  void isRegisteredForEveryTestClassThroughAutodetection() throws Exception {
    assertThat(ServiceLoader.load(Extension.class).stream().map(ServiceLoader.Provider::type))
        .contains(FlywayResetExtension.class);

    Properties junit = new Properties();
    try (var in = new ClassPathResource("junit-platform.properties").getInputStream()) {
      junit.load(in);
    }
    assertThat(junit.getProperty("junit.jupiter.extensions.autodetection.enabled"))
        .isEqualTo("true");
    assertThat(junit.getProperty("junit.jupiter.extensions.autodetection.include"))
        .isEqualTo(FlywayResetExtension.class.getName());
  }
}
