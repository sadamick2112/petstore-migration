package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.order.OrderIdAllocator;
import com.example.petstore.shared.AccountTransactions;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The MongoDB order-ID counter keeps ADR-0006: "1001" + 1, 2, 3, …, unique under concurrency, and
 * never given back when a transaction rolls back (NFR-17). Needs Docker: {@code -Pmongo}.
 */
@Tag("mongo")
@SpringBootTest
@ActiveProfiles({"test", "mongo"})
class MongoOrderIdAllocatorTests {

  private final OrderIdAllocator allocator;
  private final MongoTemplate mongo;
  private final ApplicationContext context;

  MongoOrderIdAllocatorTests(
      OrderIdAllocator allocator, MongoTemplate mongo, ApplicationContext context) {
    this.allocator = allocator;
    this.mongo = mongo;
    this.context = context;
  }

  private static long value(String id) {
    return Long.parseLong(id.substring(4));
  }

  private String nextInRolledBack(String managerName) {
    TransactionTemplate tx =
        new TransactionTemplate(context.getBean(managerName, PlatformTransactionManager.class));
    return tx.execute(status -> {
      status.setRollbackOnly();
      return allocator.next();
    });
  }

  @Test
  void theMongoCounterIsThePrimaryAllocator() {
    assertThat(allocator).isInstanceOf(MongoOrderIdAllocator.class);
  }

  @Test
  void aFreshCounterStartsAtOneLikeTheSequence() {
    mongo.dropCollection(MongoOrderIdAllocator.COLLECTION);

    assertThat(allocator.next()).isEqualTo("10011");
    assertThat(allocator.next()).isEqualTo("10012");
  }

  @Test
  void concurrentCallersNeverGetTheSameId() throws Exception {
    mongo.dropCollection(MongoOrderIdAllocator.COLLECTION);
    int threads = 8;
    int perThread = 25;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    try {
      List<Callable<List<String>>> jobs =
          IntStream.range(0, threads)
              .<Callable<List<String>>>mapToObj(t ->
                  () -> {
                    List<String> ids = new ArrayList<>();
                    for (int i = 0; i < perThread; i++) {
                      ids.add(allocator.next());
                    }
                    return ids;
                  })
              .toList();
      Set<String> all = new HashSet<>();
      int total = 0;
      for (Future<List<String>> result : pool.invokeAll(jobs)) {
        List<String> ids = result.get();
        total += ids.size();
        all.addAll(ids);
      }

      assertThat(total).isEqualTo(threads * perThread);
      assertThat(all).hasSize(total);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void aRolledBackCheckoutTransactionDoesNotGiveTheIdBack() {
    String inRolledBack = nextInRolledBack("transactionManager");

    assertThat(value(allocator.next())).isEqualTo(value(inRolledBack) + 1);
  }

  @Test
  void aRolledBackMongoTransactionDoesNotGiveTheIdBackEither() {
    String inRolledBack = nextInRolledBack(AccountTransactions.MANAGER);

    assertThat(value(allocator.next())).isEqualTo(value(inRolledBack) + 1);
  }
}
