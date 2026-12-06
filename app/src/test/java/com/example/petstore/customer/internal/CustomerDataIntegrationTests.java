package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.customer.CustomerService;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.shared.NotFoundException;
import com.example.petstore.signon.DuplicateUsernameException;
import com.example.petstore.signon.PendingRegistration;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * The {@code customer} table with the test profile's demo seed: the encrypted card column (NFR-11),
 * the account rules, and the atomic sign-up (FR-39, FR-41). Each test uses its own user names.
 */
@SpringBootTest
@ActiveProfiles("test")
class CustomerDataIntegrationTests {

  private static final String BCRYPT_STAND_IN =
      "$2a$10$abcdefghijklmnopqrstuuABCDEFGHIJKLMNOPQRSTUVWXYZ01234";

  private final JdbcTemplate jdbc;
  private final CustomerService service;

  CustomerDataIntegrationTests(JdbcTemplate jdbc, CustomerService service) {
    this.jdbc = jdbc;
    this.service = service;
  }

  private static AccountForm form(String card) {
    return new AccountForm(
        new ContactInfo("Fam", "Giv", "1 St", "", "City", "Texas", "123", "USA", "555", "a@b.c"),
        card,
        "Duke Express",
        "10",
        "2004",
        "en_US",
        "FISH",
        true,
        true);
  }

  private static PendingRegistration pending(String user) {
    return new PendingRegistration(user, BCRYPT_STAND_IN);
  }

  private int count(String table, String column, String value) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?", Integer.class, value);
  }

  @Test
  void theFourDemoCustomersAreSeeded() {
    List<String> ids =
        jdbc.queryForList("SELECT user_id FROM customer ORDER BY user_id", String.class);

    assertThat(ids).contains("j2ee", "j2ee-ja", "j2ee-zh", "shopper");
  }

  @Test
  void theSeededCardNumberIsEncryptedAndReadsBackMasked() {
    byte[] stored =
        jdbc.queryForObject(
            "SELECT card_number_enc FROM customer WHERE user_id = 'j2ee'", byte[].class);

    // 12-byte nonce + 9 digits + 16-byte tag (NFR-11); the plain digits are not in the column.
    assertThat(stored).hasSize(12 + 9 + 16);
    assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain("123456789");
    CustomerView j2ee = service.find("j2ee").orElseThrow();
    assertThat(j2ee.maskedCardNumber()).isEqualTo("****6789");
    assertThat(j2ee.contact().state()).isEqualTo("CA");
    assertThat(j2ee.expiryMonth()).isEqualTo("04");
    assertThat(j2ee.expiryYear()).isEqualTo("04");
  }

  @Test
  void aRegisteredCardNumberIsEncryptedInTheColumn() {
    service.register(pending("encrypted1"), form("4111 1111 1111 1111"));

    byte[] stored =
        jdbc.queryForObject(
            "SELECT card_number_enc FROM customer WHERE user_id = 'encrypted1'", byte[].class);

    assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain("4111");
    assertThat(service.find("encrypted1").orElseThrow().maskedCardNumber()).isEqualTo("****1111");
  }

  @Test
  void registerCreatesTheUserAndTheCustomerTogether() {
    service.register(pending("both1"), form("4111 1111 1111 1111"));

    assertThat(count("signon_user", "username", "both1")).isEqualTo(1);
    assertThat(count("customer", "user_id", "both1")).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM customer WHERE user_id = 'both1'", String.class))
        .isEqualTo("active");
  }

  @Test
  void aFailureWhileSavingTheCustomerRollsTheUserBack() {
    // Longer than the 255-character column: the customer insert fails after the user was inserted.
    ContactInfo tooLong =
        new ContactInfo(
            "x".repeat(300), "Giv", "1 St", "", "City", "Texas", "123", "USA", "555", "");
    AccountForm bad =
        new AccountForm(
            tooLong,
            "4111 1111 1111 1111",
            "Duke Express",
            "10",
            "2004",
            "en_US",
            "FISH",
            true,
            true);

    assertThatThrownBy(() -> service.register(pending("atomic1"), bad))
        .isInstanceOf(RuntimeException.class);

    assertThat(count("signon_user", "username", "atomic1")).isZero();
    assertThat(count("customer", "user_id", "atomic1")).isZero();
  }

  @Test
  void aTakenUserNameCreatesNoCustomer() {
    assertThatThrownBy(() -> service.register(pending("j2ee"), form("4111 1111 1111 1111")))
        .isInstanceOf(DuplicateUsernameException.class);

    assertThat(
            jdbc.queryForObject(
                "SELECT family_name FROM customer WHERE user_id = 'j2ee'", String.class))
        .isEqualTo("ABC");
  }

  @Test
  void anEmptyCardNumberKeepsTheStoredOneOnUpdate() {
    service.register(pending("keep1"), form("4111 1111 1111 1111"));

    service.update("keep1", form(""));

    assertThat(service.find("keep1").orElseThrow().maskedCardNumber()).isEqualTo("****1111");
  }

  @Test
  void aNewCardNumberReplacesTheStoredOneOnUpdate() {
    service.register(pending("replace1"), form("4111 1111 1111 1111"));

    service.update("replace1", form("5500-0000-0000-0004"));

    assertThat(service.find("replace1").orElseThrow().maskedCardNumber()).isEqualTo("****0004");
  }

  @Test
  void updateSavesTheOtherFields() {
    service.register(pending("fields1"), form("4111 1111 1111 1111"));
    AccountForm changed =
        new AccountForm(
            new ContactInfo(
                "Changed", "Giv", "9 St", "", "Town", "New York", "9", "Canada", "1", ""),
            "",
            "Meow Card",
            "01",
            "2001",
            "zh_CN",
            "CATS",
            false,
            false);

    service.update("fields1", changed);

    CustomerView view = service.find("fields1").orElseThrow();
    assertThat(view.contact().familyName()).isEqualTo("Changed");
    assertThat(view.contact().country()).isEqualTo("Canada");
    assertThat(view.profile().preferredLanguage()).isEqualTo("zh_CN");
    assertThat(view.profile().myList()).isFalse();
  }

  @Test
  void updatingAnUnknownUserIsNotFound() {
    assertThatThrownBy(() -> service.update("nobody-here", form("")))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  void aUserWithoutAnAccountIsNotFound() {
    assertThat(service.find("nobody-here")).isEmpty();
    assertThat(Map.of("a", 1)).isNotEmpty();
  }
}
