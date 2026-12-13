package com.example.petstore.signon.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * The demo users of {@code db/seed/demo-accounts.yml} in MongoDB, as V30_1 seeds them on H2
 * (design-spec §14.1). Only missing users are added, so users created in {@code dev} survive a
 * restart; {@link #clear()} runs after a Flyway clean, which only tests do.
 */
@Component
@Profile("mongo & (dev | test)")
class MongoSignonSeed {

  private static final Logger LOG = LoggerFactory.getLogger(MongoSignonSeed.class);
  private static final String RESOURCE = "db/seed/demo-accounts.yml";

  private final MongoTemplate mongo;
  private final SignonUsers users;
  private final PasswordEncoder encoder;

  MongoSignonSeed(MongoTemplate mongo, MongoSignonUsers users, PasswordEncoder encoder) {
    this.mongo = mongo;
    this.users = users;
    this.encoder = encoder;
  }

  void clear() {
    mongo.dropCollection(MongoSignonUsers.COLLECTION);
    LOG.info("Cleared the MongoDB sign-on users");
  }

  /** Adds the demo users that are not stored yet and returns how many it added. */
  int insertMissing() {
    int added = 0;
    for (DemoAccounts.DemoUser user : DemoAccounts.users(new ClassPathResource(RESOURCE))) {
      if (!users.exists(user.username())) {
        users.insert(user.username(), encoder.encode(user.password()));
        added++;
      }
    }
    LOG.info("Added {} missing demo users to MongoDB", added);
    return added;
  }
}
