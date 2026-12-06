package com.example.petstore.catalog.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A product ({@code product}). Read only. */
@Entity
@Table(name = "product")
class ProductEntity {

  @Id
  @Column(name = "productid")
  private String id;

  @Column(name = "catid")
  private String categoryId;

  protected ProductEntity() {}
}
