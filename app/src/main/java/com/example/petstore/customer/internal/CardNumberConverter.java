package com.example.petstore.customer.internal;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.stereotype.Component;

/**
 * Encrypts the card number on its way into {@code customer.card_number_enc} and decrypts it on the
 * way out (ADR-0013, NFR-11). Hibernate creates it through Spring, so the cipher is injected.
 */
@Converter
@Component
class CardNumberConverter implements AttributeConverter<String, byte[]> {

  private final CardCipher cipher;

  CardNumberConverter(CardCipher cipher) {
    this.cipher = cipher;
  }

  @Override
  public byte[] convertToDatabaseColumn(String cardNumber) {
    return cipher.encrypt(cardNumber);
  }

  @Override
  public String convertToEntityAttribute(byte[] stored) {
    return cipher.decrypt(stored);
  }
}
