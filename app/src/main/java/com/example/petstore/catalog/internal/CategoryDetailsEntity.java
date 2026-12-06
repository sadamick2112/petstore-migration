package com.example.petstore.catalog.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** A category in one locale ({@code category_details}). Read only. */
@Entity
@Table(name = "category_details")
@IdClass(DetailKey.class)
class CategoryDetailsEntity {

  @Id
  @Column(name = "catid")
  private String id;

  @Id private String locale;
  private String name;
  private String image;

  @Column(name = "descn")
  private String description;

  protected CategoryDetailsEntity() {}
}
