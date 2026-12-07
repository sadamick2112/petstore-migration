package com.example.petstore.signon.internal;

import com.example.petstore.signon.DuplicateUsernameException;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** {@link SignonUsers} over JDBC; it joins the caller's transaction (design-spec §3, FR-41). */
@Repository
@Profile("!mongo")
class JdbcSignonUsers implements SignonUsers {

  private final JdbcClient jdbc;

  JdbcSignonUsers(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<String> passwordHashOf(String username) {
    return jdbc.sql("SELECT password_hash FROM signon_user WHERE username = ?")
        .param(username)
        .query(String.class)
        .optional();
  }

  @Override
  public boolean exists(String username) {
    return jdbc.sql("SELECT COUNT(*) FROM signon_user WHERE username = ?")
            .param(username)
            .query(Long.class)
            .single()
        > 0;
  }

  @Override
  public void insert(String username, String passwordHash) {
    try {
      jdbc.sql("INSERT INTO signon_user (username, password_hash) VALUES (?, ?)")
          .params(username, passwordHash)
          .update();
    } catch (DuplicateKeyException e) {
      throw new DuplicateUsernameException(e);
    }
  }
}
