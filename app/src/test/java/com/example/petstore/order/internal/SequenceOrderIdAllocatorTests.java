package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.petstore.order.OrderIdAllocationException;
import com.example.petstore.order.OrderIdAllocator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** ADR-0006, NFR-17: IDs come from the {@code order_id_seq} sequence and are unique. */
@SpringBootTest
@ActiveProfiles("test")
class SequenceOrderIdAllocatorTests {

  private final OrderIdAllocator allocator;

  SequenceOrderIdAllocatorTests(OrderIdAllocator allocator) {
    this.allocator = allocator;
  }

  @Test
  void idsAreThePrefixAndTheNextSequenceValue() {
    String first = allocator.next();
    String second = allocator.next();

    assertThat(first).startsWith("1001");
    long a = Long.parseLong(first.substring(4));
    long b = Long.parseLong(second.substring(4));
    assertThat(b).isEqualTo(a + 1);
  }

  @Test
  void concurrentCallersNeverGetTheSameId() throws Exception {
    int threads = 8;
    int perThread = 25;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    try {
      List<Callable<List<String>>> jobs =
          java.util.stream.IntStream.range(0, threads)
              .<Callable<List<String>>>mapToObj(t ->
                  () -> {
                    List<String> ids = new java.util.ArrayList<>();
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
  void aDatabaseFailureIsTheTypedException() {
    JdbcTemplate broken = mock(JdbcTemplate.class);
    when(broken.queryForObject(anyString(), org.mockito.ArgumentMatchers.eq(Long.class)))
        .thenThrow(new DataAccessResourceFailureException("down"));

    assertThatThrownBy(() -> new SequenceOrderIdAllocator(broken).next())
        .isInstanceOf(OrderIdAllocationException.class)
        .hasCauseInstanceOf(DataAccessResourceFailureException.class);
  }
}
