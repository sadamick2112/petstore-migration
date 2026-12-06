package com.example.petstore.order.internal;

import com.example.petstore.cart.CartLine;
import com.example.petstore.cart.CartService;
import com.example.petstore.cart.CartView;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.order.CartEmptyException;
import com.example.petstore.order.CheckoutService;
import com.example.petstore.order.OrderCard;
import com.example.petstore.order.OrderContact;
import com.example.petstore.order.OrderEvents;
import com.example.petstore.order.OrderIdAllocator;
import com.example.petstore.order.OrderLine;
import com.example.petstore.order.OrderPlaced;
import com.example.petstore.order.PlacedOrder;
import com.example.petstore.shared.CurrentLocale;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Checkout in one transaction (design-spec §3). The empty-cart check comes before the order ID, so
 * an empty checkout uses none (ADR-0006). The cart is emptied by an {@code afterCommit} callback,
 * so a rollback keeps it (FR-66, ADR-0020). No stock check is made (AUD-36).
 */
@Service
class DefaultCheckoutService implements CheckoutService {

  /** Every order carries this dummy card, masked (ADR-0008, FR-68). */
  static final OrderCard DUMMY_CARD = new OrderCard("****2334", "Duke Express", "10/2001");

  private final CartService cart;
  private final OrderIdAllocator ids;
  private final OrderEvents events;
  private final Clock clock;
  private final CurrentLocale currentLocale;

  DefaultCheckoutService(
      CartService cart,
      OrderIdAllocator ids,
      OrderEvents events,
      Clock clock,
      CurrentLocale currentLocale) {
    this.cart = cart;
    this.ids = ids;
    this.events = events;
    this.clock = clock;
    this.currentLocale = currentLocale;
  }

  @Override
  @Transactional
  public PlacedOrder checkout(String userId, ContactInfo billTo, ContactInfo shipTo) {
    CartView view = cart.view();
    List<OrderLine> lines = purchasable(view);
    if (lines.isEmpty()) {
      throw new CartEmptyException();
    }
    String orderId = ids.next();
    events.publish(
        new OrderPlaced(
            orderId,
            userId,
            billTo.email(),
            LocalDate.now(clock),
            currentLocale.get(),
            contact(billTo),
            contact(shipTo),
            DUMMY_CARD,
            lines,
            view.total()));
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            cart.clear();
          }
        });
    return new PlacedOrder(orderId, billTo.email());
  }

  /** Purchasable lines only, numbered from "0" in cart order (design-spec §5). */
  private static List<OrderLine> purchasable(CartView view) {
    List<OrderLine> lines = new ArrayList<>();
    for (CartLine line : view.lines()) {
      if (line.purchasable()) {
        lines.add(
            new OrderLine(
                line.categoryId(),
                line.productId(),
                line.itemId(),
                Integer.toString(lines.size()),
                line.quantity(),
                line.unitPrice()));
      }
    }
    return List.copyOf(lines);
  }

  private static OrderContact contact(ContactInfo c) {
    return new OrderContact(
        c.familyName(),
        c.givenName(),
        c.street1(),
        c.street2(),
        c.city(),
        c.state(),
        c.zip(),
        c.country(),
        c.email(),
        c.phone());
  }
}
