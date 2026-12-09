package com.example.petstore.signon.internal;

import com.example.petstore.shared.AccountTransactions;
import com.example.petstore.signon.UserRegistration;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Stores the user inside the caller's sign-up transaction (design-spec §3, FR-41). */
@Service
class DefaultUserRegistration implements UserRegistration {

  private final SignonUsers users;

  DefaultUserRegistration(SignonUsers users) {
    this.users = users;
  }

  @Override
  @Transactional(transactionManager = AccountTransactions.MANAGER)
  public void register(String username, String passwordHash) {
    users.insert(username, passwordHash);
  }
}
