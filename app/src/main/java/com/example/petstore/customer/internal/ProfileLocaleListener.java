package com.example.petstore.customer.internal;

import com.example.petstore.customer.CustomerService;
import com.example.petstore.shared.CurrentLocale;
import com.example.petstore.signon.SignedOn;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Sets the session locale from the profile when a user signs on or signs up (FR-18). It handles
 * {@link SignedOn} synchronously, in the same request, so {@code signon} never depends on {@code
 * customer} (design-spec §1, §5).
 */
@Component
class ProfileLocaleListener {

  private final CustomerService customers;
  private final CurrentLocale currentLocale;

  ProfileLocaleListener(CustomerService customers, CurrentLocale currentLocale) {
    this.customers = customers;
    this.currentLocale = currentLocale;
  }

  @EventListener
  void on(SignedOn event) {
    customers
        .find(event.username())
        .ifPresent(customer -> currentLocale.set(customer.profile().preferredLanguage()));
  }
}
