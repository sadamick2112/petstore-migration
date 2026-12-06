package com.example.petstore.signon;

import jakarta.servlet.http.HttpSession;
import java.io.Serializable;
import java.util.Optional;

/**
 * A validated sign-up held in the HTTP session between {@code createuser.do} and {@code
 * createcustomer.do}; nothing is saved until step 2 (ADR-0009, FR-39). It holds the BCrypt hash,
 * never the password, and {@link #toString()} does not show it (ADR-0014).
 *
 * @param username the chosen user name, already checked against the rules and for availability
 * @param passwordHash the BCrypt hash of the chosen password
 */
public record PendingRegistration(String username, String passwordHash) implements Serializable {

  private static final long serialVersionUID = 1L;

  private static final String ATTRIBUTE = PendingRegistration.class.getName();

  /** The registration of this session, if any. A null session has none. */
  public static Optional<PendingRegistration> from(HttpSession session) {
    if (session != null && session.getAttribute(ATTRIBUTE) instanceof PendingRegistration found) {
      return Optional.of(found);
    }
    return Optional.empty();
  }

  /** Removes the registration from the session (after step 2, FR-40). */
  public static void clear(HttpSession session) {
    if (session != null) {
      session.removeAttribute(ATTRIBUTE);
    }
  }

  /** Holds this registration in the session, replacing an earlier one. */
  public void saveTo(HttpSession session) {
    session.setAttribute(ATTRIBUTE, this);
  }

  @Override
  public String toString() {
    return "PendingRegistration[username=" + username + ", passwordHash=****]";
  }
}
