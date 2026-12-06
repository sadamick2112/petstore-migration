package com.example.petstore.customer;

import com.example.petstore.signon.PendingRegistration;
import java.util.Optional;

/** Accounts: sign-up step 2, lookup and update (design-spec §1, §3). */
public interface CustomerService {

  /**
   * Creates the sign-on user and the customer in one transaction (FR-39). Nothing is saved if
   * either fails.
   *
   * @throws com.example.petstore.signon.DuplicateUsernameException if the user name was taken since
   *     step 1
   */
  void register(PendingRegistration pending, AccountForm form);

  /** The customer, if the user has an account. */
  Optional<CustomerView> find(String userId);

  /**
   * Saves the form over the stored account. An empty card number keeps the stored one (FR-45).
   *
   * @throws com.example.petstore.shared.NotFoundException if the user has no account
   */
  void update(String userId, AccountForm form);
}
