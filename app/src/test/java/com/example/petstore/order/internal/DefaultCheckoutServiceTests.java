package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.petstore.cart.CartLine;
import com.example.petstore.cart.CartService;
import com.example.petstore.cart.CartView;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.order.CartEmptyException;
import com.example.petstore.order.OrderEvents;
import com.example.petstore.order.OrderIdAllocator;
import com.example.petstore.order.OrderPlaced;
import com.example.petstore.order.PlacedOrder;
import com.example.petstore.shared.CurrentLocale;
import com.example.petstore.shared.Money;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** The checkout flow of design-spec §3 and ADR-0006, ADR-0007, ADR-0008, ADR-0020. */
class DefaultCheckoutServiceTests {

  private static final Locale EN = Locale.of("en", "US");
  // 2026-01-15T23:30:00Z is already the 16th in Tokyo: the date follows the clock's zone (FR-67).
  private static final Instant NOW = Instant.parse("2026-01-15T23:30:00Z");

  private final CartService cart = mock(CartService.class);
  private final OrderIdAllocator ids = mock(OrderIdAllocator.class);
  private final OrderEvents events = mock(OrderEvents.class);
  private final CurrentLocale locale = mock(CurrentLocale.class);

  private DefaultCheckoutService service(ZoneId zone) {
    return new DefaultCheckoutService(cart, ids, events, Clock.fixed(NOW, zone), locale);
  }

  private static final ContactInfo BILL =
      new ContactInfo(
          "B-Fam", "B-Giv", "1 B St", "B2", "B-City", "Texas", "111", "USA", "555", "bill@x.y");
  private static final ContactInfo SHIP =
      new ContactInfo(
          "S-Fam", "S-Giv", "2 S St", "", "S-City", "California", "222", "Canada", "666", "");

  private static CartLine line(String item, int qty, String price) {
    Money money = price == null ? null : Money.of(price, "USD");
    return new CartLine(item, "P-" + item, "C-" + item, "a", "n", qty, money, money != null);
  }

  private void cartOf(CartLine... lines) {
    List<CartLine> list = List.of(lines);
    Money total = Money.of("0", "USD");
    for (CartLine l : list) {
      if (l.purchasable()) {
        total = total.plus(l.unitPrice().times(l.quantity()));
      }
    }
    when(cart.view()).thenReturn(new CartView(list, list.size(), total));
  }

  @BeforeEach
  void transaction() {
    TransactionSynchronizationManager.initSynchronization();
    when(locale.get()).thenReturn(EN);
    when(ids.next()).thenReturn("10011");
  }

  @AfterEach
  void endTransaction() {
    TransactionSynchronizationManager.clear();
  }

  private void commit() {
    List<TransactionSynchronization> sync = TransactionSynchronizationManager.getSynchronizations();
    sync.forEach(TransactionSynchronization::afterCommit);
  }

  @Test
  void publishesOneEventWithTheOrderData() {
    cartOf(line("EST-1", 2, "16.50"), line("EST-4", 1, "18.50"));

    PlacedOrder placed = service(ZoneId.of("UTC")).checkout("j2ee", BILL, SHIP);

    assertThat(placed).isEqualTo(new PlacedOrder("10011", "bill@x.y"));
    ArgumentCaptor<OrderPlaced> captor = ArgumentCaptor.forClass(OrderPlaced.class);
    verify(events).publish(captor.capture());
    OrderPlaced event = captor.getValue();
    assertThat(event.orderId()).isEqualTo("10011");
    assertThat(event.userId()).isEqualTo("j2ee");
    assertThat(event.email()).isEqualTo("bill@x.y");
    assertThat(event.locale()).isEqualTo(EN);
    assertThat(event.total()).isEqualTo(Money.of("51.50", "USD"));
    assertThat(event.billTo().familyName()).isEqualTo("B-Fam");
    assertThat(event.billTo().street2()).isEqualTo("B2");
    assertThat(event.shipTo().familyName()).isEqualTo("S-Fam");
    assertThat(event.shipTo().country()).isEqualTo("Canada");
    assertThat(event.lines())
        .extracting(l ->
            l.categoryId()
                + "/"
                + l.productId()
                + "/"
                + l.itemId()
                + "/"
                + l.lineNumber()
                + "/"
                + l.quantity()
                + "/"
                + l.unitPrice().amount().toPlainString())
        .containsExactly("C-EST-1/P-EST-1/EST-1/0/2/16.50", "C-EST-4/P-EST-4/EST-4/1/1/18.50");
  }

  @Test
  void theCardIsTheMaskedDummyCard() {
    cartOf(line("EST-1", 1, "16.50"));

    service(ZoneId.of("UTC")).checkout("j2ee", BILL, SHIP);

    ArgumentCaptor<OrderPlaced> captor = ArgumentCaptor.forClass(OrderPlaced.class);
    verify(events).publish(captor.capture());
    assertThat(captor.getValue().card().maskedNumber()).isEqualTo("****2334");
    assertThat(captor.getValue().card().type()).isEqualTo("Duke Express");
    assertThat(captor.getValue().card().expiry()).isEqualTo("10/2001");
  }

  @Test
  void theOrderDateIsTodayInTheClocksZone() {
    cartOf(line("EST-1", 1, "16.50"));

    service(ZoneId.of("Asia/Tokyo")).checkout("j2ee", BILL, SHIP);

    ArgumentCaptor<OrderPlaced> captor = ArgumentCaptor.forClass(OrderPlaced.class);
    verify(events).publish(captor.capture());
    assertThat(captor.getValue().orderDate()).isEqualTo(LocalDate.of(2026, 1, 16));
  }

  @Test
  void unpurchasableLinesAreLeftOutAndLinesAreRenumbered() {
    cartOf(line("EST-15", 3, null), line("EST-1", 1, "16.50"));

    service(ZoneId.of("UTC")).checkout("j2ee", BILL, SHIP);

    ArgumentCaptor<OrderPlaced> captor = ArgumentCaptor.forClass(OrderPlaced.class);
    verify(events).publish(captor.capture());
    assertThat(captor.getValue().lines()).hasSize(1);
    assertThat(captor.getValue().lines().get(0).itemId()).isEqualTo("EST-1");
    assertThat(captor.getValue().lines().get(0).lineNumber()).isEqualTo("0");
    assertThat(captor.getValue().total()).isEqualTo(Money.of("16.50", "USD"));
  }

  @Test
  void anEmptyCartFailsBeforeAnIdIsAllocated() {
    cartOf();

    assertThatThrownBy(() -> service(ZoneId.of("UTC")).checkout("j2ee", BILL, SHIP))
        .isInstanceOf(CartEmptyException.class);

    verifyNoInteractions(ids, events);
  }

  @Test
  void aCartWithNoPurchasableLineIsEmpty() {
    cartOf(line("EST-15", 1, null));

    assertThatThrownBy(() -> service(ZoneId.of("UTC")).checkout("j2ee", BILL, SHIP))
        .isInstanceOf(CartEmptyException.class);

    verifyNoInteractions(ids, events);
  }

  @Test
  void theCartIsClearedOnlyAfterTheTransactionCommits() {
    cartOf(line("EST-1", 1, "16.50"));

    service(ZoneId.of("UTC")).checkout("j2ee", BILL, SHIP);

    verify(cart, never()).clear();
    commit();
    verify(cart).clear();
  }

  @Test
  void aFailedPublicationKeepsTheCart() {
    cartOf(line("EST-1", 1, "16.50"));
    doThrow(new IllegalStateException("boom")).when(events).publish(any());

    assertThatThrownBy(() -> service(ZoneId.of("UTC")).checkout("j2ee", BILL, SHIP))
        .isInstanceOf(IllegalStateException.class);

    // Spring would roll back and never call afterCommit; nothing was registered to run anyway.
    commit();
    verify(cart, never()).clear();
  }

  @Test
  void aFailedAllocationPublishesNothing() {
    cartOf(line("EST-1", 1, "16.50"));
    when(ids.next()).thenThrow(new IllegalStateException("sequence down"));

    assertThatThrownBy(() -> service(ZoneId.of("UTC")).checkout("j2ee", BILL, SHIP))
        .isInstanceOf(IllegalStateException.class);

    verifyNoInteractions(events);
    commit();
    verify(cart, never()).clear();
  }
}
