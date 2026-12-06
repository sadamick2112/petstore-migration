package com.example.petstore.customer.internal;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.CustomerView;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The model of the three account screens ({@code create_customer}, {@code update_customer}, {@code
 * customer}). The option lists mark the form's current value as selected and add a stored value
 * that is outside the list (FR-48).
 */
final class AccountPage {

  private AccountPage() {}

  /**
   * @param screen the bundle prefix of the screen
   * @param form the values to show
   * @param stored the account on file, or null when signing up
   * @param errorKeys message keys of the field errors, in display order
   */
  static Map<String, Object> attributes(
      String screen, AccountForm form, CustomerView stored, Collection<String> errorKeys) {
    Map<String, Object> model = new LinkedHashMap<>();
    model.put("screen", screen);
    model.put("form", form);
    model.put("errorKeys", List.copyOf(errorKeys));
    model.put("maskedCard", stored == null ? "" : stored.maskedCardNumber());
    model.put("states", Options.states(screen, form.contact().state()));
    model.put("countries", Options.countries(screen, form.contact().country()));
    model.put("cardTypes", Options.cardTypes(form.cardType()));
    model.put("months", Options.months(form.expiryMonth()));
    model.put("years", Options.years(form.expiryYear()));
    model.put("languages", Options.languages(screen, form.preferredLanguage()));
    model.put("categories", Options.categories(screen, form.favoriteCategory()));
    return model;
  }
}
