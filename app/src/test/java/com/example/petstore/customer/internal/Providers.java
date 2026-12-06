package com.example.petstore.customer.internal;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

/** An {@link ObjectProvider} that holds one bean, for unit tests of web classes. */
final class Providers {

  private Providers() {}

  static <T> ObjectProvider<T> of(Class<T> type, T bean) {
    DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
    factory.registerSingleton("bean", bean);
    return factory.getBeanProvider(type);
  }
}
