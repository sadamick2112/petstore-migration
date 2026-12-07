package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.shared.AccountTransactions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * On {@code mongo} the account manager is MongoDB's, and the primary one stays JPA for checkout and
 * the event registry (design-spec §14.1). Needs Docker: runs with {@code ./mvnw verify -Pmongo}.
 */
@Tag("mongo")
@SpringBootTest
@ActiveProfiles({"test", "mongo"})
class MongoTransactionsConfigTests {

  private final ApplicationContext context;

  MongoTransactionsConfigTests(ApplicationContext context) {
    this.context = context;
  }

  @Test
  void accountsUseMongoAndEverythingElseJpa() {
    assertThat(context.getBean(AccountTransactions.MANAGER))
        .isInstanceOf(MongoTransactionManager.class);
    assertThat(context.getBean(PlatformTransactionManager.class))
        .isInstanceOf(JpaTransactionManager.class)
        .isSameAs(context.getBean("transactionManager"));
  }
}
