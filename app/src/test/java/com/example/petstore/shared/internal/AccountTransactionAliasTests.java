package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.shared.AccountTransactions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.test.context.ActiveProfiles;

/**
 * Outside the {@code mongo} profile the account transaction manager is Boot's JPA one under a
 * second name, so sign-up and account updates run exactly as before (design-spec §14.1).
 */
@SpringBootTest
@ActiveProfiles("test")
class AccountTransactionAliasTests {

  private final ApplicationContext context;

  AccountTransactionAliasTests(ApplicationContext context) {
    this.context = context;
  }

  @Test
  void theAccountManagerIsTheJpaTransactionManager() {
    Object account = context.getBean(AccountTransactions.MANAGER);

    assertThat(account).isInstanceOf(JpaTransactionManager.class);
    assertThat(account).isSameAs(context.getBean("transactionManager"));
  }
}
