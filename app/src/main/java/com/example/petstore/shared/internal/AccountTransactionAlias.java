package com.example.petstore.shared.internal;

import com.example.petstore.shared.AccountTransactions;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * {@link AccountTransactions#MANAGER} is an alias of {@code transactionManager}: Boot's JPA manager
 * outside {@code mongo}, so account transactions run exactly as before, and on {@code mongo} the
 * only manager, MongoDB's from Spring Modulith (design-spec §14.1, T-MONGO-NOH2). An alias, not a
 * second bean, because any other transaction manager bean makes Boot's JPA one back off.
 */
@Configuration(proxyBeanMethods = false)
class AccountTransactionAlias {

  @Bean
  static BeanDefinitionRegistryPostProcessor accountTransactionManagerAlias() {
    return (BeanDefinitionRegistry registry) ->
        registry.registerAlias("transactionManager", AccountTransactions.MANAGER);
  }
}
