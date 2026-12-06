package com.example.petstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.shared.Money;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/** NFR-13: no string form of an order value prints a card number, an address or the XML. */
class OrderRedactionTests {

  private static final OrderContact CONTACT =
      new OrderContact(
          "Secretfamily",
          "Secretgiven",
          "1 Secret Street",
          "Secret Unit",
          "Secretcity",
          "Texas",
          "75001",
          "USA",
          "secret@example.com",
          "555-0100");

  @Test
  void aContactPrintsNoField() {
    assertThat(CONTACT.toString())
        .doesNotContain("Secret", "secret", "75001", "555-0100")
        .contains("OrderContact");
  }

  @Test
  void anOrderPrintsOnlyIdsAndCounts() {
    OrderPlaced event =
        new OrderPlaced(
            "10011",
            "j2ee",
            "secret@example.com",
            LocalDate.of(2026, 1, 15),
            Locale.US,
            CONTACT,
            CONTACT,
            new OrderCard("****2334", "Duke Express", "10/2001"),
            List.of(new OrderLine("FISH", "FI-SW-01", "EST-1", "0", 1, Money.of("16.50", "USD"))),
            Money.of("16.50", "USD"));

    assertThat(event.toString())
        .contains("10011", "j2ee")
        .doesNotContain("Secret", "secret", "2334", "Street", "Duke Express");
  }

  @Test
  void aDocumentOmitsItsXml() {
    PlacedOrderDocument document = new PlacedOrderDocument("10011", "<PurchaseOrder>secret</>");

    assertThat(document.toString()).contains("10011").doesNotContain("secret", "PurchaseOrder");
  }
}
