package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.customer.AccountForm;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;

/**
 * Field errors become a {@link BindException}, which the shared REST handler maps to 400 (§4, §10).
 */
class AccountErrorsTests {

  @Test
  void eachErrorBecomesAFieldErrorWhoseMessageIsTheKey() {
    Map<String, String> errors = new LinkedHashMap<>();
    errors.put("contact.familyName", "contact.familyName.required");
    errors.put("cardType", "card.type.invalid");
    AccountForm form = new AccountForm(null, "", "", "", "", "en_US", "FISH", false, false);

    BindException exception = AccountErrors.toBindException(form, errors);

    assertThat(exception.getBindingResult().getFieldErrors())
        .extracting(FieldError::getField, FieldError::getDefaultMessage)
        .containsExactly(
            org.assertj.core.api.Assertions.tuple(
                "contact.familyName", "contact.familyName.required"),
            org.assertj.core.api.Assertions.tuple("cardType", "card.type.invalid"));
  }

  @Test
  void theMessageHasNoRejectedValueSoACardNumberIsNeverCopiedIn() {
    AccountForm form =
        new AccountForm(null, "4111 1111 1111 1111", "", "", "", "en_US", "FISH", false, false);

    BindException exception =
        AccountErrors.toBindException(form, Map.of("cardNumber", "card.number.format"));

    assertThat(exception.getBindingResult().getFieldError("cardNumber").getRejectedValue())
        .isNull();
    assertThat(exception.toString()).doesNotContain("4111");
  }
}
