package com.example.petstore.catalog.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** A product in one locale ({@code product_details}). Read only. */
@Entity
@Table(name = "product_details")
@IdClass(DetailKey.class)
class ProductDetailsEntity {

  @Id
  @Column(name = "productid")
  private String id;

  @Id private String locale;
  private String name;
  private String image;

  @Column(name = "descn")
  private String description;

  protected ProductDetailsEntity() {}
}
