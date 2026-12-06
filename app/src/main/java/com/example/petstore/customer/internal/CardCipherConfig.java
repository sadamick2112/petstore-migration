package com.example.petstore.customer.internal;

import com.example.petstore.shared.NonceSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Builds the card cipher from {@code petstore.card-key} (ADR-0013 addendum). A missing or malformed
 * key stops startup in every profile, including {@code prod} (NFR-11).
 */
@Configuration(proxyBeanMethods = false)
class CardCipherConfig {

  @Bean
  CardCipher cardCipher(@Value("${petstore.card-key:}") String key, NonceSource nonces) {
    return new CardCipher(CardKey.parse(key), nonces);
  }
}
