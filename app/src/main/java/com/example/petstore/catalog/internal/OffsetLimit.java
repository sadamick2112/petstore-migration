package com.example.petstore.catalog.internal;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * An arbitrary row offset and a row limit (LIMIT/OFFSET, design-spec §3). {@code PageRequest} only
 * allows offsets that are a multiple of the size, but {@code start} is any number.
 */
final class OffsetLimit implements Pageable {

  private final long offset;
  private final int size;

  OffsetLimit(long offset, int size) {
    if (offset < 0 || size < 1) {
      throw new IllegalArgumentException("offset must be >= 0 and size >= 1");
    }
    this.offset = offset;
    this.size = size;
  }

  @Override
  public int getPageNumber() {
    return (int) (offset / size);
  }

  @Override
  public int getPageSize() {
    return size;
  }

  @Override
  public long getOffset() {
    return offset;
  }

  @Override
  public Sort getSort() {
    return Sort.unsorted();
  }

  @Override
  public Pageable next() {
    return new OffsetLimit(offset + size, size);
  }

  @Override
  public Pageable previousOrFirst() {
    return new OffsetLimit(Math.max(offset - size, 0), size);
  }

  @Override
  public Pageable first() {
    return new OffsetLimit(0, size);
  }

  @Override
  public Pageable withPage(int pageNumber) {
    return new OffsetLimit((long) pageNumber * size, size);
  }

  @Override
  public boolean hasPrevious() {
    return offset > 0;
  }
}
