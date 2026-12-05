package com.example.petstore.shared;

/** An unknown ID, or a row missing in the current locale: renders the localized 404 (§10). */
public class NotFoundException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public NotFoundException(String message) {
    super(message);
  }
}
