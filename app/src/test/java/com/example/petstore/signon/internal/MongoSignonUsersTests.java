package com.example.petstore.signon.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.signon.DuplicateUsernameException;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/**
 * The {@code signonUsers} collection (design-spec §14.1): the demo users, exact-match names and a
 * unique name. Needs Docker: runs with {@code ./mvnw verify -Pmongo}.
 */
@Tag("mongo")
@SpringBootTest
@ActiveProfiles({"test", "mongo"})
class MongoSignonUsersTests {

  private static final String HASH = "$2a$10$abcdefghijklmnopqrstuuABCDEFGHIJKLMNOPQRSTUVWXYZ01234";

  private final SignonUsers users;
  private final MongoTemplate mongo;
  private final MongoSignonSeed seed;
  private final PasswordEncoder encoder;

  MongoSignonUsersTests(
      SignonUsers users, MongoTemplate mongo, MongoSignonSeed seed, PasswordEncoder encoder) {
    this.users = users;
    this.mongo = mongo;
    this.seed = seed;
    this.encoder = encoder;
  }

  private static List<DemoAccounts.DemoUser> demoUsers() {
    return DemoAccounts.users(new ClassPathResource("db/seed/demo-accounts.yml"));
  }

  @Test
  void theMongoStoreIsThePrimaryOne() {
    assertThat(users).isInstanceOf(MongoSignonUsers.class);
  }

  @Test
  void theDemoUsersAreSeededWithTheirHashes() {
    for (DemoAccounts.DemoUser user : demoUsers()) {
      assertThat(users.passwordHashOf(user.username()))
          .as(user.username())
          .hasValueSatisfying(hash -> assertThat(encoder.matches(user.password(), hash)).isTrue());
    }
    assertThat(mongo.getCollection(MongoSignonUsers.COLLECTION).countDocuments())
        .isGreaterThanOrEqualTo(demoUsers().size());
  }

  @Test
  void namesMatchExactly() {
    assertThat(users.exists("j2ee")).isTrue();
    assertThat(users.exists("J2EE")).isFalse();
    assertThat(users.passwordHashOf("j2ee ")).isEmpty();
  }

  @Test
  void insertStoresTheNameAndHash() {
    users.insert("mongo-user1", HASH);

    assertThat(users.passwordHashOf("mongo-user1")).hasValue(HASH);
    assertThat(mongo.findById("mongo-user1", Document.class, MongoSignonUsers.COLLECTION))
        .isEqualTo(new Document("_id", "mongo-user1").append("passwordHash", HASH));
  }

  @Test
  void aTakenNameIsTheDuplicateException() {
    assertThatThrownBy(() -> users.insert("j2ee", HASH))
        .isInstanceOf(DuplicateUsernameException.class);
  }

  @Test
  void theSeedOnlyAddsMissingUsersAndClearEmptiesTheCollection() {
    users.insert("mongo-user2", HASH);
    mongo.remove(new Document("_id", "shopper"), MongoSignonUsers.COLLECTION);

    assertThat(seed.insertMissing()).isEqualTo(1);
    assertThat(users.exists("shopper")).isTrue();
    assertThat(users.passwordHashOf("mongo-user2")).hasValue(HASH);

    seed.clear();
    assertThat(mongo.getCollection(MongoSignonUsers.COLLECTION).countDocuments()).isZero();
    assertThat(seed.insertMissing()).isEqualTo(demoUsers().size());
  }
}
