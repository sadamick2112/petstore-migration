package com.example.petstore.customer.internal;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * The demo customers of {@code db/seed/demo-accounts.yml} in MongoDB, as V40_1 seeds them on H2
 * (design-spec §14.1), with the card number encrypted. Only missing customers are added, so
 * accounts created in {@code dev} survive a restart; {@link #clear()} runs after a Flyway clean,
 * which only tests do.
 */
@Component
@Profile("mongo & (dev | test)")
class MongoCustomerSeed {

  private static final Logger LOG = LoggerFactory.getLogger(MongoCustomerSeed.class);
  private static final String RESOURCE = "db/seed/demo-accounts.yml";
  private static final String ACTIVE = "active";

  private final MongoTemplate mongo;
  private final CardCipher cipher;

  MongoCustomerSeed(MongoTemplate mongo, CardCipher cipher) {
    this.mongo = mongo;
    this.cipher = cipher;
  }

  void clear() {
    mongo.dropCollection(MongoCustomerStore.COLLECTION);
    LOG.info("Cleared the MongoDB customers");
  }

  /** Adds the demo customers that are not stored yet and returns how many it added. */
  int insertMissing() {
    int added = 0;
    for (DemoCustomers.DemoCustomer c : DemoCustomers.customers(new ClassPathResource(RESOURCE))) {
      if (mongo.findById(c.username(), Document.class, MongoCustomerStore.COLLECTION) == null) {
        mongo.insert(
            CustomerDocuments.toDocument(record(c), cipher), MongoCustomerStore.COLLECTION);
        added++;
      }
    }
    LOG.info("Added {} missing demo customers to MongoDB", added);
    return added;
  }

  private static CustomerRecord record(DemoCustomers.DemoCustomer c) {
    return new CustomerRecord(
        c.username(),
        ACTIVE,
        c.familyName(),
        c.givenName(),
        c.email(),
        c.phone(),
        c.street1(),
        c.street2(),
        c.city(),
        c.state(),
        c.zip(),
        c.country(),
        c.cardNumber(),
        c.cardType(),
        c.cardExpiry(),
        c.preferredLanguage(),
        c.favoriteCategory(),
        c.myList(),
        c.banner());
  }
}
