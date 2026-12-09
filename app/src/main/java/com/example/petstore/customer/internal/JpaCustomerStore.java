package com.example.petstore.customer.internal;

import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** {@link CustomerStore} over JPA, the default store (design-spec §6). */
@Repository
@Profile("!mongo")
class JpaCustomerStore implements CustomerStore {

  private final CustomerRepository customers;

  JpaCustomerStore(CustomerRepository customers) {
    this.customers = customers;
  }

  @Override
  public void insert(CustomerEntity customer) {
    customers.saveAndFlush(customer);
  }

  @Override
  public Optional<CustomerEntity> find(String userId) {
    return customers.findById(userId);
  }

  @Override
  public void save(CustomerEntity customer) {
    customers.save(customer);
  }
}
