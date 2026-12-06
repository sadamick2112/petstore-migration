package com.example.petstore.order.internal;

import com.example.petstore.customer.CustomerService;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.order.CartEmptyException;
import com.example.petstore.order.CheckoutService;
import com.example.petstore.order.PlacedOrder;
import com.example.petstore.shared.NotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * The checkout screens on the legacy URLs (design-spec §2, §3). The form and {@code order.do} need
 * sign-on (ADR-0010); {@code order.do} is POST only, so a GET is a 405 (FR-34). The user comes only
 * from the signed-on principal (NFR-25). A failure inside checkout is not caught here: the shared
 * handler shows {@code general_error} with a correlation ID (FR-66).
 */
@Controller
class OrderController {

  private static final String FORM = "order/enter_order_information";
  private static final String COMPLETE = "order/order_complete";
  private static final String EMPTY = "order/cart_empty_order_error";

  // ObjectProviders keep this controller loadable in web slice tests that scan controllers but not
  // the beans behind them (as in customer and signon).
  private final ObjectProvider<CheckoutService> checkout;
  private final ObjectProvider<CustomerService> customers;
  private final ObjectProvider<OrderFormValidator> validator;

  OrderController(
      ObjectProvider<CheckoutService> checkout,
      ObjectProvider<CustomerService> customers,
      ObjectProvider<OrderFormValidator> validator) {
    this.checkout = checkout;
    this.customers = customers;
    this.validator = validator;
  }

  @GetMapping("/enter_order_information.screen")
  String form(Principal principal, Model model) {
    CustomerView account =
        customers
            .getObject()
            .find(principal.getName())
            .orElseThrow(() -> new NotFoundException("No account for the signed-on user"));
    model.addAllAttributes(attributes(OrderFormFields.prefill(account.contact()), List.of()));
    return FORM;
  }

  @GetMapping("/cart_empty_order_error.screen")
  String emptyError() {
    return EMPTY;
  }

  @PostMapping("/order.do")
  String place(HttpServletRequest request, Principal principal, Model model) {
    return place(request::getParameter, principal, model);
  }

  /**
   * Validates, then places the order. Invalid input shows the form again with the entered values
   * (FR-62); an empty cart shows {@code cart_empty_order_error} (FR-61).
   */
  String place(Function<String, String> parameters, Principal principal, Model model) {
    OrderForm form = OrderFormFields.read(parameters);
    Map<String, String> errors = validator.getObject().validate(form);
    if (!errors.isEmpty()) {
      model.addAllAttributes(attributes(form, errors.values()));
      return FORM;
    }
    try {
      PlacedOrder placed =
          checkout.getObject().checkout(principal.getName(), form.billTo(), form.shipTo());
      model.addAttribute("orderId", placed.orderId());
      model.addAttribute("email", placed.email());
      return COMPLETE;
    } catch (CartEmptyException e) {
      return EMPTY;
    }
  }

  private static Map<String, Object> attributes(OrderForm form, Collection<String> errorKeys) {
    return Map.of(
        "form", form,
        "errorKeys", List.copyOf(errorKeys),
        "billStates", OrderOptions.states(form.billTo().state()),
        "shipStates", OrderOptions.states(form.shipTo().state()),
        "billCountries", OrderOptions.billingCountries(form.billTo().country()),
        "shipCountries", OrderOptions.shippingCountries(form.shipTo().country()));
  }
}
