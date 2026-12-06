package com.example.petstore.order.internal;

import java.util.Map;
import org.springframework.validation.BindException;
import org.springframework.validation.DirectFieldBindingResult;
import org.springframework.validation.FieldError;

/**
 * Turns field errors into a {@link BindException}, which the shared REST handler maps to 400 with a
 * {@code fields} map of message keys (design-spec §4, §10). The rejected value is not copied in.
 */
final class OrderErrors {

  private static final String OBJECT = "order";

  private OrderErrors() {}

  static BindException toBindException(OrderForm form, Map<String, String> errors) {
    DirectFieldBindingResult result = new DirectFieldBindingResult(form, OBJECT);
    errors.forEach((field, key) ->
        result.addError(new FieldError(OBJECT, field, null, false, new String[] {key}, null, key)));
    return new BindException(result);
  }
}
