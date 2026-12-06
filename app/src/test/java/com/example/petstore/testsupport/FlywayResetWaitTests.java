package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.petstore.contract.support.FlywayResetExtension;
import com.example.petstore.order.PlacedOrderDocument;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.modulith.events.core.EventPublicationRegistry;
import org.springframework.modulith.events.core.PublicationTargetIdentifier;
import org.springframework.modulith.events.core.TargetEventPublication;

/**
 * The reset waits for in-flight order hand-offs before it cleans the database (contract review
 * finding S2), so a late hand-off from one class never lands in the next class's outbox.
 */
class FlywayResetWaitTests {

  /** A minimal outbox; the reset only clears it. */
  static final class Outbox implements PurchaseOrderOutbox {
    private final List<PlacedOrderDocument> documents = new ArrayList<>();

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
      documents.clear();
    }
  }

  private static GenericApplicationContext testContext(
      Flyway flyway, PurchaseOrderOutbox outbox, EventPublicationRegistry registry) {
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles("test");
    GenericApplicationContext context = new GenericApplicationContext();
    context.setEnvironment(environment);
    context.registerBean(Flyway.class, () -> flyway);
    if (outbox != null) {
      context.registerBean(PurchaseOrderOutbox.class, () -> outbox);
    }
    context.registerBean(EventPublicationRegistry.class, () -> registry);
    context.refresh();
    return context;
  }

  @Test
  void waitsForIncompletePublicationsBeforeCleaning() {
    Flyway flyway = mock(Flyway.class);
    EventPublicationRegistry registry = mock(EventPublicationRegistry.class);
    TargetEventPublication inFlight = mock(TargetEventPublication.class);
    List<TargetEventPublication> pending = List.of(inFlight);
    List<TargetEventPublication> none = List.of();
    when(registry.findIncompletePublications())
        .thenReturn(pending)
        .thenReturn(pending)
        .thenReturn(none);

    try (GenericApplicationContext context = testContext(flyway, new Outbox(), registry)) {
      assertThat(FlywayResetExtension.reset(context, Duration.ofSeconds(5))).isTrue();
    }

    verify(flyway).clean();
    verify(flyway).migrate();
  }

  @Test
  void failsWithoutCleaningWhenHandOffsStayIncomplete() {
    Flyway flyway = mock(Flyway.class);
    EventPublicationRegistry registry = mock(EventPublicationRegistry.class);
    TargetEventPublication stuck = mock(TargetEventPublication.class);
    when(registry.findIncompletePublications()).thenReturn(List.of(stuck));

    try (GenericApplicationContext context = testContext(flyway, new Outbox(), registry)) {
      assertThatIllegalStateException()
          .isThrownBy(() -> FlywayResetExtension.reset(context, Duration.ofMillis(200)))
          .withMessageContaining("incomplete");
    }

    verify(flyway, never()).clean();
  }

  @Test
  void theFailureNamesTheTestClassAndTheStuckPublications() {
    Flyway flyway = mock(Flyway.class);
    EventPublicationRegistry registry = mock(EventPublicationRegistry.class);
    TargetEventPublication stuck = mock(TargetEventPublication.class);
    UUID id = UUID.fromString("00000000-0000-0000-0000-000000000042");
    when(stuck.getIdentifier()).thenReturn(id);
    when(stuck.getEvent()).thenReturn(new SampleEvent("secret-card-detail"));
    when(stuck.getTargetIdentifier())
        .thenReturn(PublicationTargetIdentifier.of("order.internal.OpcHandoffListener.on"));
    when(registry.findIncompletePublications()).thenReturn(List.of(stuck));

    try (GenericApplicationContext context = testContext(flyway, new Outbox(), registry)) {
      assertThatIllegalStateException()
          .isThrownBy(() ->
              FlywayResetExtension.reset(
                  context, Duration.ofMillis(200), "com.example.SomeOrderTest"))
          .withMessageContaining("com.example.SomeOrderTest")
          .withMessageContaining(id.toString())
          .withMessageContaining("SampleEvent")
          .withMessageContaining("order.internal.OpcHandoffListener.on")
          .withMessageNotContaining("secret-card-detail");
    }
  }

  /** A stand-in event; its contents must never reach the message. */
  record SampleEvent(String detail) {}

  @Test
  void doesNotConsultTheRegistryWithoutAnOutbox() {
    // Before T-ORDER there is no outbox bean and no event_publication table.
    Flyway flyway = mock(Flyway.class);
    EventPublicationRegistry registry = mock(EventPublicationRegistry.class);

    try (GenericApplicationContext context = testContext(flyway, null, registry)) {
      assertThat(FlywayResetExtension.reset(context, Duration.ofSeconds(1))).isTrue();
    }

    verifyNoInteractions(registry);
    verify(flyway).clean();
  }
}
