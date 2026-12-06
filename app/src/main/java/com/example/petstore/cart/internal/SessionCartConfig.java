package com.example.petstore.cart.internal;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.ScopedProxyMode;
import org.springframework.web.context.annotation.SessionScope;

/**
 * The one {@link Cart} per HTTP session (ADR-0020). A new session, such as after sign-off
 * (ADR-0009), gets a new empty cart.
 */
@Configuration(proxyBeanMethods = false)
class SessionCartConfig {

  @Bean
  @SessionScope(proxyMode = ScopedProxyMode.TARGET_CLASS)
  Cart cart() {
    return new Cart();
  }
}
