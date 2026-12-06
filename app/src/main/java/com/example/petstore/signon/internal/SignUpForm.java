package com.example.petstore.signon.internal;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The new-customer form of {@code signon.screen} (FR-36, FR-37). The messages are keys of the
 * message bundle (ADR-0016). Limits kept from legacy: 25 characters, no {@code %} or {@code *} in
 * the user name, no minimum password length; the empty and mismatch checks are new (ADR-0012).
 * {@link #toString()} never shows the passwords (ADR-0014).
 */
record SignUpForm(
    @NotEmpty(message = "signup.username.required")
        @Size(max = 25, message = "signup.username.size")
        @Pattern(regexp = "[^%*]*", message = "signup.username.chars")
        String username,
    @NotEmpty(message = "signup.password.required")
        @Size(max = 25, message = "signup.password.size")
        String password,
    String passwordRepeat) {

  @AssertTrue(message = "signup.password2.match")
  boolean isPasswordRepeated() {
    return password == null || password.equals(passwordRepeat);
  }

  @Override
  public String toString() {
    return "SignUpForm[username=" + username + ", password=****, passwordRepeat=****]";
  }
}
