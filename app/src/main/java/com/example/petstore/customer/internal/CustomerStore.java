package com.example.petstore.customer.internal;

import java.util.Optional;

/**
 * Persistence of customers, owned by the module so the store can be swapped (CLAUDE.md; design-spec
 * §14.1). Calls join the caller's account transaction.
 */
interface CustomerStore {

  /** Stores a new customer; the user ID must not be taken. */
  void insert(CustomerEntity customer);

  Optional<CustomerEntity> find(String userId);

  /** Stores the changes made to a customer returned by {@link #find}. */
  void save(CustomerEntity customer);
}
