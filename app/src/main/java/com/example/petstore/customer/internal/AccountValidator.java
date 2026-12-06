package com.example.petstore.customer.internal;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.customer.CustomerView;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * The account rules of design-spec §8 (FR-46, FR-47, FR-48, ADR-0016): Bean Validation for the
 * required and format rules, then the list rules, which depend on the stored account. A value that
 * is already stored is always accepted, so editing never rejects what is on file (OQ24). Errors map
 * a field path to a message key.
 */
@Component
class AccountValidator {

  private final Validator validator;

  AccountValidator(Validator validator) {
    this.validator = validator;
  }

  /**
   * Checks the form.
   *
   * @param stored the account being edited, or null when creating one
   * @return field path to message key, in a stable order; empty when valid
   */
  Map<String, String> validate(AccountForm form, CustomerView stored) {
    Map<String, String> declared = new TreeMap<>();
    for (ConstraintViolation<AccountForm> violation : validator.validate(form)) {
      declared.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage());
    }
    Map<String, String> errors = new LinkedHashMap<>(declared);
    checkCard(form, stored, errors);
    checkContactLists(form.contact(), stored, errors);
    return errors;
  }

  private static void checkCard(AccountForm form, CustomerView stored, Map<String, String> errors) {
    String number = form.cardNumber();
    if (number == null || number.isBlank()) {
      if (stored == null) {
        errors.put("cardNumber", "card.number.required");
      }
    } else if (!CardNumbers.isValidFormat(number)) {
      errors.put("cardNumber", "card.number.format");
    }
    requireOneOf(
        errors,
        "cardType",
        "card.type.invalid",
        form.cardType(),
        Options.CARD_TYPES,
        stored == null ? null : stored.cardType());
    requireOneOf(
        errors,
        "expiryMonth",
        "card.expiryMonth.invalid",
        form.expiryMonth(),
        Options.MONTHS,
        stored == null ? null : stored.expiryMonth());
    requireOneOf(
        errors,
        "expiryYear",
        "card.expiryYear.invalid",
        form.expiryYear(),
        Options.YEARS,
        stored == null ? null : stored.expiryYear());
  }

  private static void checkContactLists(
      ContactInfo contact, CustomerView stored, Map<String, String> errors) {
    ContactInfo before = stored == null ? null : stored.contact();
    if (!isBlank(contact.state()) && !errors.containsKey("contact.state")) {
      requireOneOf(
          errors,
          "contact.state",
          "contact.state.invalid",
          contact.state(),
          Options.STATES,
          before == null ? null : before.state());
    }
    if (!isBlank(contact.country())) {
      requireOneOf(
          errors,
          "contact.country",
          "contact.country.invalid",
          contact.country(),
          Options.COUNTRIES,
          before == null ? null : before.country());
    }
  }

  private static void requireOneOf(
      Map<String, String> errors,
      String field,
      String key,
      String value,
      List<String> allowed,
      String stored) {
    boolean ok = value != null && (allowed.contains(value) || value.equals(stored));
    if (!ok) {
      errors.put(field, key);
    }
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
