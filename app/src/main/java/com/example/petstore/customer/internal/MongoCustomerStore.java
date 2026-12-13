package com.example.petstore.customer.internal;

import java.util.Optional;
import org.bson.Document;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

/**
 * {@link CustomerStore} over the {@code customers} collection (branch {@code spike/mongodb};
 * ADR-0024 addendum 2026-12-07, design-spec §14.1). {@code _id} is the user name, so a second
 * customer for a name fails as the primary key does. Calls join the caller's MongoDB account
 * transaction, so sign-up commits the user and the customer together (FR-39).
 */
@Repository
@Primary
@Profile("mongo")
class MongoCustomerStore implements CustomerStore {

  static final String COLLECTION = "customers";

  private final MongoTemplate mongo;
  private final CardCipher cipher;

  MongoCustomerStore(MongoTemplate mongo, CardCipher cipher) {
    this.mongo = mongo;
    this.cipher = cipher;
  }

  @Override
  public void insert(CustomerEntity customer) {
    mongo.insert(CustomerDocuments.toDocument(customer.toRecord(), cipher), COLLECTION);
  }

  @Override
  public Optional<CustomerEntity> find(String userId) {
    return Optional.ofNullable(mongo.findById(userId, Document.class, COLLECTION))
        .map(d -> CustomerEntity.fromRecord(CustomerDocuments.toRecord(d, cipher)));
  }

  @Override
  public void save(CustomerEntity customer) {
    mongo.save(CustomerDocuments.toDocument(customer.toRecord(), cipher), COLLECTION);
  }
}
