package com.example.petstore.customer.internal;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.CustomerService;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.signon.PendingRegistration;
import java.util.Optional;
import java.util.function.Function;

/** A {@link CustomerService} whose lookup is a function, for unit tests of collaborators. */
final class StubCustomerService implements CustomerService {

  private final Function<String, Optional<CustomerView>> lookup;

  StubCustomerService(Function<String, Optional<CustomerView>> lookup) {
    this.lookup = lookup;
  }

  @Override
  public void register(PendingRegistration pending, AccountForm form) {
    throw new UnsupportedOperationException();
  }

  @Override
  public Optional<CustomerView> find(String userId) {
    return lookup.apply(userId);
  }

  @Override
  public void update(String userId, AccountForm form) {
    throw new UnsupportedOperationException();
  }
}
