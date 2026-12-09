package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.shared.AccountTransactions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * On {@code mongo} there is one transaction manager, MongoDB's: checkout, the event registry and
 * the account services all use it, the accounts through their alias (design-spec §14.1,
 * T-MONGO-NOH2). Needs Docker: runs with {@code ./mvnw verify -Pmongo}.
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
  void theOnlyTransactionManagerIsMongoDbsAndTheAccountsShareIt() {
    assertThat(context.getBeanNamesForType(PlatformTransactionManager.class)).hasSize(1);
    assertThat(context.getBean("transactionManager")).isInstanceOf(MongoTransactionManager.class);
    assertThat(context.getBean(AccountTransactions.MANAGER))
        .isSameAs(context.getBean("transactionManager"));
  }
}
