package com.example.petstore.customer.internal;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.CustomerService;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.shared.NotFoundException;
import com.example.petstore.signon.PendingRegistration;
import com.example.petstore.signon.UserRegistration;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Accounts over {@link CustomerRepository}; sign-up is one transaction (design-spec §3, FR-39). */
@Service
class DefaultCustomerService implements CustomerService {

  private final CustomerRepository customers;
  private final UserRegistration users;

  DefaultCustomerService(CustomerRepository customers, UserRegistration users) {
    this.customers = customers;
    this.users = users;
  }

  @Override
  @Transactional
  public void register(PendingRegistration pending, AccountForm form) {
    users.register(pending.username(), pending.passwordHash());
    customers.saveAndFlush(CustomerEntity.create(pending.username(), form));
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<CustomerView> find(String userId) {
    return customers.findById(userId).map(CustomerEntity::toView);
  }

  @Override
  @Transactional
  public void update(String userId, AccountForm form) {
    customers
        .findById(userId)
        .orElseThrow(() -> new NotFoundException("No account for the signed-on user"))
        .apply(form);
  }
}
