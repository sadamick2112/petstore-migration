package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.petstore.order.OrderIdAllocationException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.MongoDatabaseFactory;

/**
 * A counter edited by hand can hold another number type: mongosh stores a plain {@code 10} as a
 * double, and {@code $inc} keeps it a double. A whole number of any type still gives the next ID;
 * anything else is the typed allocation failure, never a raw exception (ADR-0024 review fixes).
 */
class MongoOrderIdAllocatorStoredValueTests {

  @SuppressWarnings("unchecked")
  private static MongoOrderIdAllocator returning(Object value) {
    MongoCollection<Document> counters = mock(MongoCollection.class);
    when(counters.findOneAndUpdate(
            any(Bson.class), any(Bson.class), any(FindOneAndUpdateOptions.class)))
        .thenReturn(new Document("_id", MongoOrderIdAllocator.COUNTER_ID).append("value", value));
    MongoDatabase database = mock(MongoDatabase.class);
    when(database.getCollection(MongoOrderIdAllocator.COLLECTION)).thenReturn(counters);
    MongoDatabaseFactory factory = mock(MongoDatabaseFactory.class);
    when(factory.getMongoDatabase()).thenReturn(database);
    return new MongoOrderIdAllocator(factory);
  }

  @Test
  void aLongValueIsTheNextId() {
    assertThat(returning(7L).next()).isEqualTo("10017");
  }

  @Test
  void anInt32ValueIsTheNextId() {
    assertThat(returning(11).next()).isEqualTo("100111");
  }

  @Test
  void aWholeDoubleValueIsTheNextId() {
    assertThat(returning(12.0).next()).isEqualTo("100112");
  }

  @Test
  void aFractionalValueIsTheTypedException() {
    assertThatThrownBy(() -> returning(12.5).next()).isInstanceOf(OrderIdAllocationException.class);
  }

  @Test
  void aNonNumericValueIsTheTypedException() {
    assertThatThrownBy(() -> returning("12").next()).isInstanceOf(OrderIdAllocationException.class);
  }
}
