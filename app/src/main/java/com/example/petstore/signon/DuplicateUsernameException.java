package com.example.petstore.signon;

/**
 * A user name that already exists (FR-38, ADR-0009). HTML shows {@code duplicate_account}, REST
 * answers 409 (design-spec §10).
 */
public class DuplicateUsernameException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** The message names no user: it must not reach a page or a log with account data. */
  public DuplicateUsernameException() {
    super("The user name is already in use");
  }

  public DuplicateUsernameException(Throwable cause) {
    super("The user name is already in use", cause);
  }
}
