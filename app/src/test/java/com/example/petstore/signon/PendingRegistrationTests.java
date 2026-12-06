package com.example.petstore.signon;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

/**
 * The registration held in the session between {@code createuser.do} and {@code createcustomer.do}.
 */
class PendingRegistrationTests {

  private static final String HASH = "$2a$10$demo-hash-for-tests-only";

  @Test
  void toStringNeverShowsTheHash() {
    String text = new PendingRegistration("newuser", HASH).toString();

    assertThat(text).contains("newuser").doesNotContain(HASH).doesNotContain("$2a");
  }

  @Test
  void savedRegistrationIsFoundInTheSession() {
    MockHttpSession session = new MockHttpSession();
    PendingRegistration pending = new PendingRegistration("newuser", HASH);

    pending.saveTo(session);

    assertThat(PendingRegistration.from(session)).contains(pending);
  }

  @Test
  void noRegistrationInAnEmptySession() {
    assertThat(PendingRegistration.from(new MockHttpSession())).isEmpty();
  }

  @Test
  void noRegistrationWithoutASession() {
    assertThat(PendingRegistration.from(null)).isEmpty();
  }

  @Test
  void clearRemovesTheRegistration() {
    MockHttpSession session = new MockHttpSession();
    new PendingRegistration("newuser", HASH).saveTo(session);

    PendingRegistration.clear(session);

    assertThat(PendingRegistration.from(session)).isEmpty();
  }

  @Test
  void aSecondSaveReplacesTheFirst() {
    MockHttpSession session = new MockHttpSession();
    new PendingRegistration("first", HASH).saveTo(session);
    new PendingRegistration("second", HASH).saveTo(session);

    assertThat(PendingRegistration.from(session))
        .map(PendingRegistration::username)
        .contains("second");
  }
}
