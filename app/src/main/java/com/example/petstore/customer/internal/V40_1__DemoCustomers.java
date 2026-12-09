package com.example.petstore.customer.internal;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Seeds the four legacy demo customers (Populate-UTF8.xml:86-203) with the card number encrypted
 * (design-spec §6, ADR-0005, ADR-0013). It is a bean because Boot hands every {@code JavaMigration}
 * bean to Flyway whatever the locations are, so it is active in {@code dev} and {@code test} only.
 * The class name is Flyway's naming rule for version 40.1.
 */
@Component
@Profile("(dev | test) & !mongo")
class V40_1__DemoCustomers extends BaseJavaMigration {

  private static final String RESOURCE = "db/seed/demo-accounts.yml";

  private static final String INSERT =
      "INSERT INTO customer (user_id, status, family_name, given_name, email, phone, street1,"
          + " street2, city, state, zip, country, card_number_enc, card_type, card_expiry,"
          + " preferred_language, favorite_category, my_list, banner)"
          + " VALUES (?, 'active', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

  private final CardCipher cipher;

  V40_1__DemoCustomers(CardCipher cipher) {
    this.cipher = cipher;
  }

  @Override
  public void migrate(Context context) throws SQLException {
    try (PreparedStatement insert = context.getConnection().prepareStatement(INSERT)) {
      for (DemoCustomers.DemoCustomer c :
          DemoCustomers.customers(new ClassPathResource(RESOURCE))) {
        int i = 1;
        insert.setString(i++, c.username());
        insert.setString(i++, c.familyName());
        insert.setString(i++, c.givenName());
        insert.setString(i++, c.email());
        insert.setString(i++, c.phone());
        insert.setString(i++, c.street1());
        insert.setString(i++, c.street2());
        insert.setString(i++, c.city());
        insert.setString(i++, c.state());
        insert.setString(i++, c.zip());
        insert.setString(i++, c.country());
        insert.setBytes(i++, cipher.encrypt(c.cardNumber()));
        insert.setString(i++, c.cardType());
        insert.setString(i++, c.cardExpiry());
        insert.setString(i++, c.preferredLanguage());
        insert.setString(i++, c.favoriteCategory());
        insert.setBoolean(i++, c.myList());
        insert.setBoolean(i++, c.banner());
        insert.executeUpdate();
      }
    }
  }
}
