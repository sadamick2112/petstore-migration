package com.example.petstore.shared;

/**
 * The transaction manager of sign-up and account changes (FR-39; design-spec §14.1). By default it
 * is the JPA manager under a second name; on the MongoDB spike's {@code mongo} profile it is a
 * {@code MongoTransactionManager}, so the user and the customer documents commit together.
 */
public final class AccountTransactions {

  /** The bean name for {@code @Transactional(transactionManager = ...)}. */
  public static final String MANAGER = "accountTransactionManager";

  private AccountTransactions() {}
}
