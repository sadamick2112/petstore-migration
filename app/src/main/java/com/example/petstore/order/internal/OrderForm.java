package com.example.petstore.order.internal;

import com.example.petstore.customer.ContactInfo;
import jakarta.validation.Valid;

/**
 * What the order form and {@code POST /api/v1/orders} send (design-spec §4, §8): the billing and
 * the shipping contact. A missing contact is an empty one, so every required-field rule applies.
 */
record OrderForm(@Valid ContactInfo billTo, @Valid ContactInfo shipTo) {

  OrderForm {
    if (billTo == null) {
      billTo = ContactInfo.empty();
    }
    if (shipTo == null) {
      shipTo = ContactInfo.empty();
    }
  }
}
