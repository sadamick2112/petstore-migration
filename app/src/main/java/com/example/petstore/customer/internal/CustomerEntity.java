package com.example.petstore.customer.internal;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.customer.ProfileView;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

/**
 * The flattened customer record (design-spec §6, DC-9): contact, address, card and profile of the
 * six legacy tables in one row, keyed by the sign-on user name. The card number is encrypted by
 * {@link CardNumberConverter}. {@link #toString()} shows only the user name (NFR-13).
 */
@Entity
@Table(name = "customer")
class CustomerEntity implements Persistable<String> {

  private static final String ACTIVE = "active";

  @Id
  @Column(name = "user_id")
  private String userId;

  @Column(name = "status")
  private String status;

  @Column(name = "family_name")
  private String familyName;

  @Column(name = "given_name")
  private String givenName;

  @Column(name = "email")
  private String email;

  @Column(name = "phone")
  private String phone;

  @Column(name = "street1")
  private String street1;

  @Column(name = "street2")
  private String street2;

  @Column(name = "city")
  private String city;

  @Column(name = "state")
  private String state;

  @Column(name = "zip")
  private String zip;

  @Column(name = "country")
  private String country;

  @Convert(converter = CardNumberConverter.class)
  @Column(name = "card_number_enc")
  private String cardNumber;

  @Column(name = "card_type")
  private String cardType;

  @Column(name = "card_expiry")
  private String cardExpiry;

  @Column(name = "preferred_language")
  private String preferredLanguage;

  @Column(name = "favorite_category")
  private String favoriteCategory;

  @Column(name = "my_list")
  private boolean myList;

  @Column(name = "banner")
  private boolean banner;

  @Transient private boolean isNew = true;

  /** For JPA. */
  protected CustomerEntity() {}

  static CustomerEntity create(String userId, AccountForm form) {
    CustomerEntity entity = new CustomerEntity();
    entity.userId = userId;
    entity.status = ACTIVE;
    entity.apply(form);
    return entity;
  }

  /** Copies the form over the record; an empty card number keeps the stored one (FR-45). */
  void apply(AccountForm form) {
    ContactInfo contact = form.contact();
    familyName = contact.familyName();
    givenName = contact.givenName();
    email = contact.email();
    phone = contact.phone();
    street1 = contact.street1();
    street2 = contact.street2();
    city = contact.city();
    state = contact.state();
    zip = contact.zip();
    country = contact.country();
    if (form.cardNumber() != null && !form.cardNumber().isBlank()) {
      cardNumber = form.cardNumber();
    }
    cardType = form.cardType();
    cardExpiry = form.expiryMonth() + "/" + form.expiryYear();
    preferredLanguage = form.preferredLanguage();
    favoriteCategory = form.favoriteCategory();
    myList = form.myList();
    banner = form.banner();
  }

  CustomerView toView() {
    int slash = cardExpiry == null ? -1 : cardExpiry.indexOf('/');
    String month =
        cardExpiry == null ? "" : slash < 0 ? cardExpiry : cardExpiry.substring(0, slash);
    String year = slash < 0 ? "" : cardExpiry.substring(slash + 1);
    return new CustomerView(
        userId,
        new ContactInfo(
            familyName, givenName, street1, street2, city, state, zip, country, phone, email),
        CardNumbers.mask(cardNumber),
        cardType,
        month,
        year,
        new ProfileView(preferredLanguage, favoriteCategory, myList, banner));
  }

  String status() {
    return status;
  }

  /** A plain copy of every field, for a store without JPA (design-spec §14.1). */
  CustomerRecord toRecord() {
    return new CustomerRecord(
        userId,
        status,
        familyName,
        givenName,
        email,
        phone,
        street1,
        street2,
        city,
        state,
        zip,
        country,
        cardNumber,
        cardType,
        cardExpiry,
        preferredLanguage,
        favoriteCategory,
        myList,
        banner);
  }

  /** The customer stored as {@code record}: not new, so it can be updated. */
  static CustomerEntity fromRecord(CustomerRecord record) {
    CustomerEntity entity = new CustomerEntity();
    entity.userId = record.userId();
    entity.status = record.status();
    entity.familyName = record.familyName();
    entity.givenName = record.givenName();
    entity.email = record.email();
    entity.phone = record.phone();
    entity.street1 = record.street1();
    entity.street2 = record.street2();
    entity.city = record.city();
    entity.state = record.state();
    entity.zip = record.zip();
    entity.country = record.country();
    entity.cardNumber = record.cardNumber();
    entity.cardType = record.cardType();
    entity.cardExpiry = record.cardExpiry();
    entity.preferredLanguage = record.preferredLanguage();
    entity.favoriteCategory = record.favoriteCategory();
    entity.myList = record.myList();
    entity.banner = record.banner();
    entity.markNotNew();
    return entity;
  }

  /** For tests of the expiry parsing. */
  void setCardExpiryForTest(String expiry) {
    this.cardExpiry = expiry;
  }

  @Override
  public String getId() {
    return userId;
  }

  @Override
  public boolean isNew() {
    return isNew;
  }

  @PostLoad
  @PostPersist
  void markNotNew() {
    this.isNew = false;
  }

  @Override
  public String toString() {
    return "CustomerEntity[userId=" + userId + "]";
  }
}
