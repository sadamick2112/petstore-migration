package com.example.petstore.signon.internal;

import java.util.Optional;

/**
 * Persistence of {@code signon_user}, owned by the {@code signon} module (design-spec §6). The
 * relational implementation can be swapped without touching the callers (CLAUDE.md).
 */
interface SignonUsers {

  /** The stored password hash of a user, if the user exists. The name is matched exactly. */
  Optional<String> passwordHashOf(String username);

  boolean exists(String username);

  /** Inserts a user; throws {@link com.example.petstore.signon.DuplicateUsernameException}. */
  void insert(String username, String passwordHash);
}
