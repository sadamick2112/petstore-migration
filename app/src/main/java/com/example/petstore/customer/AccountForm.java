package com.example.petstore.customer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * What the account create and edit forms, and {@code PUT /api/v1/account}, send (design-spec §4
 * {@code Account}, §8). The list rules that depend on the stored account are checked by the module
 * ({@code AccountValidator}). The card number is empty on edit to keep the stored one (FR-45);
 * {@link #toString()} never shows it (NFR-13).
 *
 * @param contact contact and address; never null
 * @param cardNumber digits, spaces or dashes; empty on edit means keep
 * @param cardType one of the card types, or the stored one
 * @param expiryMonth {@code 01} to {@code 12}, or the stored one
 * @param expiryYear {@code 2001} to {@code 2005}, or the stored one
 * @param preferredLanguage {@code en_US}, {@code ja_JP} or {@code zh_CN}
 * @param favoriteCategory {@code BIRDS}, {@code CATS}, {@code DOGS}, {@code FISH} or {@code
 *     REPTILES}
 * @param myList whether the my-list area is shown
 * @param banner whether the advice banner is shown
 */
public record AccountForm(
    @Valid ContactInfo contact,
    String cardNumber,
    String cardType,
    String expiryMonth,
    String expiryYear,
    @NotBlank(message = "profile.language.invalid")
        @Pattern(regexp = "en_US|ja_JP|zh_CN", message = "profile.language.invalid")
        String preferredLanguage,
    @NotBlank(message = "profile.favoriteCategory.invalid")
        @Pattern(
            regexp = "BIRDS|CATS|DOGS|FISH|REPTILES",
            message = "profile.favoriteCategory.invalid")
        String favoriteCategory,
    boolean myList,
    boolean banner) {

  public AccountForm {
    if (contact == null) {
      contact = ContactInfo.empty();
    }
  }

  /** The same form with another card number; the screens show a form with it emptied (ADR-0013). */
  public AccountForm withCardNumber(String number) {
    return new AccountForm(
        contact,
        number,
        cardType,
        expiryMonth,
        expiryYear,
        preferredLanguage,
        favoriteCategory,
        myList,
        banner);
  }

  @Override
  public String toString() {
    return "AccountForm[contact="
        + contact
        + ", cardNumber=****, cardType="
        + cardType
        + ", expiryMonth="
        + expiryMonth
        + ", expiryYear="
        + expiryYear
        + ", preferredLanguage="
        + preferredLanguage
        + ", favoriteCategory="
        + favoriteCategory
        + ", myList="
        + myList
        + ", banner="
        + banner
        + "]";
  }
}
