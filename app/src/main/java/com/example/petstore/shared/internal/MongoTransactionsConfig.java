package com.example.petstore.shared.internal;

import com.example.petstore.shared.AccountTransactions;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.transaction.TransactionManagerCustomizers;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.orm.jpa.JpaTransactionManager;

/**
 * The two transaction managers of the MongoDB spike (ADR-0024 addendum 2026-12-07, design-spec
 * §14.1): MongoDB's for sign-up and account changes (FR-39 needs the user and the customer to
 * commit together), and the JPA one, primary, for checkout, the event registry and the catalog. The
 * JPA manager is declared here because Boot's backs off once another manager exists.
 */
@Configuration(proxyBeanMethods = false)
@Profile("mongo")
class MongoTransactionsConfig {

  @Bean
  @Primary
  JpaTransactionManager transactionManager(
      EntityManagerFactory entityManagerFactory,
      ObjectProvider<TransactionManagerCustomizers> customizers) {
    JpaTransactionManager manager = new JpaTransactionManager(entityManagerFactory);
    customizers.ifAvailable(c -> c.customize(manager));
    return manager;
  }

  @Bean(AccountTransactions.MANAGER)
  MongoTransactionManager accountTransactionManager(MongoDatabaseFactory databaseFactory) {
    return new MongoTransactionManager(databaseFactory);
  }
}
