package com.example.petstore.catalog.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** An item ({@code item}). Read only. */
@Entity
@Table(name = "item")
class ItemEntity {

  @Id
  @Column(name = "itemid")
  private String id;

  @Column(name = "productid")
  private String productId;

  protected ItemEntity() {}
}
