package com.example.petstore.signon.internal;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Seeds the four legacy demo users with BCrypt hashes (design-spec §6, ADR-0005, ADR-0012, NFR-10).
 * It is a bean because Boot hands every {@code JavaMigration} bean to Flyway whatever the locations
 * are, so it is active in {@code dev} and {@code test} only. The class name is Flyway's naming rule
 * for version 30.1.
 */
@Component
@Profile("(dev | test) & !mongo")
class V30_1__DemoUsers extends BaseJavaMigration {

  private static final String RESOURCE = "db/seed/demo-accounts.yml";

  private final PasswordEncoder encoder;

  V30_1__DemoUsers(PasswordEncoder encoder) {
    this.encoder = encoder;
  }

  @Override
  public void migrate(Context context) throws SQLException {
    try (PreparedStatement insert =
        context
            .getConnection()
            .prepareStatement("INSERT INTO signon_user (username, password_hash) VALUES (?, ?)")) {
      for (DemoAccounts.DemoUser user : DemoAccounts.users(new ClassPathResource(RESOURCE))) {
        insert.setString(1, user.username());
        insert.setString(2, encoder.encode(user.password()));
        insert.executeUpdate();
      }
    }
  }
}
