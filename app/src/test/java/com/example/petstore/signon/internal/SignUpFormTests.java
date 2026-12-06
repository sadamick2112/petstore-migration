package com.example.petstore.signon.internal;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The registration rules of ADR-0012 and its addendum (FR-36, FR-37). Errors are message keys. */
class SignUpFormTests {

  private static final Validator VALIDATOR =
      Validation.buildDefaultValidatorFactory().getValidator();

  private static List<String> errors(String username, String password, String repeat) {
    return VALIDATOR.validate(new SignUpForm(username, password, repeat)).stream()
        .map(v -> v.getMessage())
        .sorted()
        .toList();
  }

  @Test
  void aValidRegistrationHasNoErrors() {
    assertThat(errors("newuser1", "pw", "pw")).isEmpty();
  }

  @Test
  void limitsAreInclusive() {
    String twentyFive = "abcdefghijklmnopqrstuvwxy";
    assertThat(errors(twentyFive, twentyFive, twentyFive)).isEmpty();
  }

  @Test
  void aOneCharacterPasswordIsAccepted() {
    assertThat(errors("u", "x", "x")).isEmpty();
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "'' | pw | pw | signup.username.required",
        "abcdefghijklmnopqrstuvwxyz | pw | pw | signup.username.size",
        "new%user | pw | pw | signup.username.chars",
        "new*user | pw | pw | signup.username.chars",
        "newuser | '' | '' | signup.password.required",
        "newuser | abcdefghijklmnopqrstuvwxyz | abcdefghijklmnopqrstuvwxyz | signup.password.size",
        "newuser | pw | other | signup.password2.match"
      })
  void eachRuleHasItsOwnKey(String user, String password, String repeat, String key) {
    assertThat(errors(user, password, repeat)).containsExactly(key);
  }

  @Test
  void nullFieldsCountAsEmpty() {
    assertThat(errors(null, null, null))
        .containsExactly("signup.password.required", "signup.username.required");
  }

  @Test
  void aMissingRepeatDiffersFromThePassword() {
    assertThat(errors("newuser", "pw", null)).containsExactly("signup.password2.match");
  }

  @Test
  void toStringNeverShowsThePasswords() {
    String text = new SignUpForm("newuser", "secret-one", "secret-two").toString();

    assertThat(text).contains("newuser").doesNotContain("secret-one").doesNotContain("secret-two");
  }
}
