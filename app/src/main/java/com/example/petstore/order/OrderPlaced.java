package com.example.petstore.order;

import com.example.petstore.shared.Money;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Published inside the checkout transaction (design-spec §5). Its {@code toString} prints only the
 * order ID, the user and the line count, never the card number or an address (NFR-13).
 */
public record OrderPlaced(
    String orderId,
    String userId,
    String email,
    LocalDate orderDate,
    Locale locale,
    OrderContact billTo,
    OrderContact shipTo,
    OrderCard card,
    List<OrderLine> lines,
    Money total) {

  @Override
  public String toString() {
    return "OrderPlaced[orderId="
        + orderId
        + ", userId="
        + userId
        + ", lines="
        + (lines == null ? 0 : lines.size())
        + "]";
  }
}
