package com.example.petstore.order.internal;

import com.example.petstore.order.CartEmptyException;
import com.example.petstore.order.CheckoutService;
import com.example.petstore.order.PlacedOrder;
import java.security.Principal;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/v1/orders} (design-spec §4, ADR-0004): the same cart, session, rules and
 * checkout as the form. Sign-on and the CSRF header are enforced by the filter chain (ADR-0010,
 * ADR-0011). Invalid input is a {@link org.springframework.validation.BindException}, which the
 * shared REST handler turns into 400 with {@code fields}; an empty cart is 409.
 */
@RestController
@RequestMapping("/api/v1/orders")
class OrderApiController {

  /** The REST {@code Error} for an empty cart; the shared handler cannot know this exception. */
  record ConflictBody(int status, String error, String correlationId) {}

  // ObjectProviders keep this controller loadable in web slice tests (see OrderController).
  private final ObjectProvider<CheckoutService> checkout;
  private final ObjectProvider<OrderFormValidator> validator;

  OrderApiController(
      ObjectProvider<CheckoutService> checkout, ObjectProvider<OrderFormValidator> validator) {
    this.checkout = checkout;
    this.validator = validator;
  }

  @PostMapping
  ResponseEntity<PlacedOrder> place(@RequestBody OrderForm form, Principal principal)
      throws Exception {
    Map<String, String> errors = validator.getObject().validate(form);
    if (!errors.isEmpty()) {
      throw OrderErrors.toBindException(form, errors);
    }
    PlacedOrder placed =
        checkout.getObject().checkout(principal.getName(), form.billTo(), form.shipTo());
    return ResponseEntity.status(HttpStatus.CREATED).body(placed);
  }

  @ExceptionHandler(CartEmptyException.class)
  ResponseEntity<ConflictBody> cartEmpty() {
    HttpStatus status = HttpStatus.CONFLICT;
    return ResponseEntity.status(status)
        .body(new ConflictBody(status.value(), status.getReasonPhrase(), MDC.get("correlationId")));
  }
}
