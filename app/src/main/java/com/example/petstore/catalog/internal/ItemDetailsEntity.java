package com.example.petstore.catalog.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** An item in one locale ({@code item_details}). Read only. */
@Entity
@Table(name = "item_details")
@IdClass(DetailKey.class)
class ItemDetailsEntity {

  @Id
  @Column(name = "itemid")
  private String id;

  @Id private String locale;

  @Column(name = "listprice")
  private BigDecimal listPrice;

  @Column(name = "unitcost")
  private BigDecimal unitCost;

  private String image;

  @Column(name = "descn")
  private String description;

  @Column(name = "attr1")
  private String attr1;

  @Column(name = "attr2")
  private String attr2;

  @Column(name = "attr3")
  private String attr3;

  @Column(name = "attr4")
  private String attr4;

  @Column(name = "attr5")
  private String attr5;

  protected ItemDetailsEntity() {}
}
