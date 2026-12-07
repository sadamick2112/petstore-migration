package com.example.petstore.order.internal;

import com.example.petstore.order.OrderIdAllocationException;
import com.example.petstore.order.OrderIdAllocator;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Order IDs from the {@code order_id_seq} database sequence (ADR-0006). A sequence value is never
 * given out twice and is not rolled back, so a failed checkout can leave a gap (NFR-17). The call
 * joins no transaction of its own: the sequence is atomic in the database.
 */
@Component
@Profile("!mongo")
class SequenceOrderIdAllocator implements OrderIdAllocator {

  private final JdbcTemplate jdbc;

  SequenceOrderIdAllocator(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public String next() {
    try {
      Long value = jdbc.queryForObject("SELECT NEXT VALUE FOR order_id_seq", Long.class);
      return OrderIds.format(value);
    } catch (DataAccessException | NullPointerException e) {
      throw new OrderIdAllocationException(e);
    }
  }
}
