package com.example.petstore.signon.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import com.example.petstore.signon.DuplicateUsernameException;
import java.util.Optional;
import org.bson.Document;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/**
 * {@link SignonUsers} over the {@code signonUsers} collection (branch {@code spike/mongodb};
 * ADR-0024 addendum 2026-12-07, design-spec §14.1): {@code {_id: username, passwordHash}}. {@code
 * _id} keeps the name unique and exact-match, as the primary key does. Calls join the caller's
 * MongoDB account transaction.
 */
@Repository
@Primary
@Profile("mongo")
class MongoSignonUsers implements SignonUsers {

  static final String COLLECTION = "signonUsers";
  static final String PASSWORD_HASH = "passwordHash";

  private final MongoTemplate mongo;

  MongoSignonUsers(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  @Override
  public Optional<String> passwordHashOf(String username) {
    return Optional.ofNullable(mongo.findById(username, Document.class, COLLECTION))
        .map(user -> user.getString(PASSWORD_HASH));
  }

  @Override
  public boolean exists(String username) {
    return mongo.exists(new Query(where("_id").is(username)), COLLECTION);
  }

  @Override
  public void insert(String username, String passwordHash) {
    try {
      mongo.insert(new Document("_id", username).append(PASSWORD_HASH, passwordHash), COLLECTION);
    } catch (DuplicateKeyException e) {
      throw new DuplicateUsernameException(e);
    }
  }
}
