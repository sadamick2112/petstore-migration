package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.customer.CustomerService;
import com.example.petstore.signon.DuplicateUsernameException;
import com.example.petstore.signon.PendingRegistration;
import java.nio.charset.StandardCharsets;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * The {@code customers} collection and sign-up on MongoDB (design-spec §14.1): the demo customers,
 * the encrypted card (NFR-11), the account rules and the atomic sign-up (FR-39) in a MongoDB
 * transaction. Needs Docker: runs with {@code ./mvnw verify -Pmongo}.
 */
@Tag("mongo")
@SpringBootTest
@ActiveProfiles({"test", "mongo"})
class MongoCustomerStoreTests {

  private static final String HASH = "$2a$10$abcdefghijklmnopqrstuuABCDEFGHIJKLMNOPQRSTUVWXYZ01234";
  private static final String USERS = "signonUsers";

  private final CustomerStore store;
  private final CustomerService service;
  private final MongoTemplate mongo;
  private final MongoCustomerSeed seed;

  MongoCustomerStoreTests(
      CustomerStore store, CustomerService service, MongoTemplate mongo, MongoCustomerSeed seed) {
    this.store = store;
    this.service = service;
    this.mongo = mongo;
    this.seed = seed;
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

  private long count(String collection, String id) {
    return mongo.getCollection(collection).countDocuments(new Document("_id", id));
  }

  @Test
  void theMongoStoreIsThePrimaryOne() {
    assertThat(store).isInstanceOf(MongoCustomerStore.class);
  }

  @Test
  void theFourDemoCustomersAreSeededWithAnEncryptedCard() {
    for (String user : new String[] {"j2ee", "j2ee-ja", "j2ee-zh", "shopper"}) {
      assertThat(service.find(user)).as(user).isPresent();
    }
    Document j2ee = mongo.findById("j2ee", Document.class, MongoCustomerStore.COLLECTION);
    byte[] stored = j2ee.get("cardNumberEnc", Binary.class).getData();
    assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain("123456789");
    assertThat(service.find("j2ee").orElseThrow().maskedCardNumber()).endsWith("6789");
  }

  @Test
  void registerCreatesTheUserAndTheCustomerTogether() {
    service.register(new PendingRegistration("mongo-both1", HASH), form("4111 1111 1111 1111"));

    assertThat(count(USERS, "mongo-both1")).isOne();
    assertThat(store.find("mongo-both1"))
        .hasValueSatisfying(c -> assertThat(c.status()).isEqualTo("active"));
  }

  @Test
  void aFailureWhileSavingTheCustomerRollsTheUserBack() {
    // A customer document without a user: the customer insert fails after the user insert.
    mongo.insert(new Document("_id", "mongo-atomic1"), MongoCustomerStore.COLLECTION);

    assertThatThrownBy(() ->
            service.register(
                new PendingRegistration("mongo-atomic1", HASH), form("4111 1111 1111 1111")))
        .isInstanceOf(RuntimeException.class);

    assertThat(count(USERS, "mongo-atomic1")).isZero();
  }

  @Test
  void aTakenUserNameCreatesNoCustomer() {
    assertThatThrownBy(() ->
            service.register(new PendingRegistration("j2ee", HASH), form("4111 1111 1111 1111")))
        .isInstanceOf(DuplicateUsernameException.class);

    assertThat(service.find("j2ee").orElseThrow().contact().familyName()).isNotEqualTo("Fam");
  }

  @Test
  void updateSavesTheFormAndAnEmptyCardKeepsTheStoredOne() {
    service.register(new PendingRegistration("mongo-upd1", HASH), form("4111 1111 1111 1111"));
    AccountForm changed =
        new AccountForm(
            new ContactInfo("New", "Giv", "2 St", "", "Town", "Ohio", "9", "USA", "777", "x@y.z"),
            "",
            "Duke Express",
            "11",
            "2005",
            "ja_JP",
            "DOGS",
            false,
            false);

    service.update("mongo-upd1", changed);

    var view = service.find("mongo-upd1").orElseThrow();
    assertThat(view.contact().familyName()).isEqualTo("New");
    assertThat(view.expiryMonth()).isEqualTo("11");
    assertThat(view.profile().preferredLanguage()).isEqualTo("ja_JP");
    assertThat(view.maskedCardNumber()).endsWith("1111");
  }

  @Test
  void theSeedOnlyAddsMissingCustomersAndClearEmptiesTheCollection() {
    mongo.remove(new Document("_id", "shopper"), MongoCustomerStore.COLLECTION);

    assertThat(seed.insertMissing()).isEqualTo(1);
    assertThat(store.find("shopper")).isPresent();

    seed.clear();
    assertThat(mongo.getCollection(MongoCustomerStore.COLLECTION).countDocuments()).isZero();
    assertThat(seed.insertMissing()).isEqualTo(4);
  }
}
