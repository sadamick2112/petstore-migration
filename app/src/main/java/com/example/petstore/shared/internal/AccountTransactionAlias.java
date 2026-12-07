package com.example.petstore.shared.internal;

import com.example.petstore.shared.AccountTransactions;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Outside {@code mongo}, {@link AccountTransactions#MANAGER} is an alias of Boot's JPA {@code
 * transactionManager}: account transactions run exactly as before (design-spec §14.1). An alias,
 * not a second bean, because any other transaction manager bean makes Boot's JPA one back off.
 */
@Configuration(proxyBeanMethods = false)
@Profile("!mongo")
class AccountTransactionAlias {

  @Bean
  static BeanDefinitionRegistryPostProcessor accountTransactionManagerAlias() {
    return (BeanDefinitionRegistry registry) ->
        registry.registerAlias("transactionManager", AccountTransactions.MANAGER);
  }
}
