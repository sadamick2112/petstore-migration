package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.example.petstore.order.OrderCard;
import com.example.petstore.order.OrderContact;
import com.example.petstore.order.OrderEvents;
import com.example.petstore.order.OrderLine;
import com.example.petstore.order.OrderPlaced;
import com.example.petstore.shared.Money;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * On {@code mongo} the {@code OrderPlaced} publication is written in checkout's MongoDB
 * transaction: a rollback leaves no publication, a commit stores one that the hand-off completes
 * (NFR-18, design-spec §14.1, T-MONGO-NOH2). Needs Docker: runs with {@code ./mvnw verify -Pmongo}.
 */
@Tag("mongo")
@SpringBootTest
@ActiveProfiles({"test", "mongo"})
class MongoOrderEventTransactionTests {

  private static final String PUBLICATIONS = "event_publication";

  private final OrderEvents events;
  private final MongoTemplate mongo;
  private final TransactionTemplate checkoutTransaction;

  MongoOrderEventTransactionTests(
      OrderEvents events, MongoTemplate mongo, PlatformTransactionManager transactionManager) {
    this.events = events;
    this.mongo = mongo;
    this.checkoutTransaction = new TransactionTemplate(transactionManager);
  }

  private static OrderPlaced event(String orderId) {
    OrderContact contact =
        new OrderContact("F", "G", "1 St", "", "City", "Texas", "75001", "USA", "a@b.c", "555");
    return new OrderPlaced(
        orderId,
        "j2ee",
        "a@b.c",
        LocalDate.of(2026, 1, 15),
        Locale.of("en", "US"),
        contact,
        contact,
        new OrderCard("****2334", "Duke Express", "10/2001"),
        List.of(new OrderLine("FISH", "FI-SW-01", "EST-1", "0", 2, Money.of("16.50", "USD"))),
        Money.of("33.00", "USD"));
  }

  private long publications() {
    return mongo.getCollection(PUBLICATIONS).countDocuments();
  }

  @Test
  void aRolledBackCheckoutLeavesNoPublication() {
    long before = publications();

    checkoutTransaction.executeWithoutResult(status -> {
      events.publish(event("80001"));
      status.setRollbackOnly();
    });

    assertThat(publications()).isEqualTo(before);
  }

  @Test
  void aCommittedCheckoutStoresThePublicationAndTheHandOffCompletesIt() {
    long before = publications();

    checkoutTransaction.executeWithoutResult(status -> events.publish(event("80002")));

    assertThat(publications()).isEqualTo(before + 1);
    Query incomplete = new Query(Criteria.where("completionDate").isNull());
    await().atMost(Duration.ofSeconds(10)).until(() -> mongo.count(incomplete, PUBLICATIONS) == 0);
  }
}
