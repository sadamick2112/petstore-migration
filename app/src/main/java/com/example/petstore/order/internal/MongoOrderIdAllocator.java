package com.example.petstore.order.internal;

import com.example.petstore.order.OrderIdAllocationException;
import com.example.petstore.order.OrderIdAllocator;
import com.mongodb.MongoException;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Updates;
import org.bson.Document;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.stereotype.Component;

/**
 * Order IDs from the {@code counters} collection (branch {@code spike/mongodb}; ADR-0024 addendum
 * 2026-12-07, design-spec §14.1): {@code {_id: "orderId", value}} incremented atomically, starting
 * at 1 like {@code order_id_seq} (ADR-0006). It goes straight to the driver, outside any Spring
 * transaction, so a rolled-back checkout never gives an ID back (NFR-17).
 */
@Component
@Primary
@Profile("mongo")
class MongoOrderIdAllocator implements OrderIdAllocator {

  static final String COLLECTION = "counters";
  static final String COUNTER_ID = "orderId";
  private static final String VALUE = "value";
  private static final FindOneAndUpdateOptions UPSERT_RETURN_NEW =
      new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER);

  private final MongoDatabaseFactory databaseFactory;

  MongoOrderIdAllocator(MongoDatabaseFactory databaseFactory) {
    this.databaseFactory = databaseFactory;
  }

  @Override
  public String next() {
    try {
      Document counter =
          databaseFactory
              .getMongoDatabase()
              .getCollection(COLLECTION)
              .findOneAndUpdate(
                  Filters.eq("_id", COUNTER_ID), Updates.inc(VALUE, 1L), UPSERT_RETURN_NEW);
      return OrderIds.format(wholeNumber(counter.get(VALUE)));
    } catch (MongoException | NullPointerException e) {
      throw new OrderIdAllocationException(e);
    }
  }

  /**
   * The counter as a long. A hand-edited counter can be an Int32 or a double (mongosh stores a
   * plain {@code 10} as a double); a whole number of any of these types is accepted.
   */
  private static long wholeNumber(Object value) {
    return switch (value) {
      case Long l -> l;
      case Integer i -> i;
      case Double d when d == Math.rint(d) && Math.abs(d) < 0x1p63 -> d.longValue();
      case null, default ->
          throw new OrderIdAllocationException(
              new IllegalStateException("The order-ID counter is not a whole number: " + value));
    };
  }
}
