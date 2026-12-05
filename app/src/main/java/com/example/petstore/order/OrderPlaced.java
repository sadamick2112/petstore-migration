package com.example.petstore.order;

import com.example.petstore.shared.Money;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Published inside the checkout transaction (design-spec §5). Its {@code toString} must never print
 * the card number or addresses in full (NFR-13); that is implemented in T-ORDER.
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
    Money total) {}
