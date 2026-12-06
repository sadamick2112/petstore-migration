package com.example.petstore.order.internal;

import com.example.petstore.customer.ContactInfo;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * The rules of the order form (design-spec §8, FR-62, ADR-0016): the contact rules of Bean
 * Validation for billing and shipping, then the option lists (state; country, with shipping without
 * China). Errors map a field path such as {@code billTo.city} to a message key.
 */
@Component
class OrderFormValidator {

  private final Validator validator;

  OrderFormValidator(Validator validator) {
    this.validator = validator;
  }

  /**
   * @return field path to message key, in a stable order; empty when valid
   */
  Map<String, String> validate(OrderForm form) {
    Map<String, String> declared = new TreeMap<>();
    for (ConstraintViolation<OrderForm> violation : validator.validate(form)) {
      declared.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage());
    }
    Map<String, String> errors = new LinkedHashMap<>(declared);
    lists("billTo", form.billTo(), OrderOptions.BILLING_COUNTRIES, errors);
    lists("shipTo", form.shipTo(), OrderOptions.SHIPPING_COUNTRIES, errors);
    return errors;
  }

  private static void lists(
      String prefix, ContactInfo contact, List<String> countries, Map<String, String> errors) {
    String state = contact.state();
    if (!isBlank(state) && !OrderOptions.STATES.contains(state)) {
      errors.put(prefix + ".state", "contact.state.invalid");
    }
    String country = contact.country();
    if (!isBlank(country) && !countries.contains(country)) {
      errors.put(prefix + ".country", "contact.country.invalid");
    }
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
