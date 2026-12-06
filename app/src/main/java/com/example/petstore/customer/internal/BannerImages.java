package com.example.petstore.customer.internal;

import java.util.Locale;

/** The advice banner image of a favourite category ({@code BannerHelper.java:59-72}, FR-13). */
final class BannerImages {

  private BannerImages() {}

  /** The image file name; an unknown category gets the dogs banner, as legacy. */
  static String forCategory(String categoryId) {
    return switch (categoryId.toLowerCase(Locale.ROOT)) {
      case "cats" -> "banner_cats.gif";
      case "reptiles" -> "banner_reptiles.gif";
      case "birds" -> "banner_birds.gif";
      case "fish" -> "banner_fish.gif";
      default -> "banner_dogs.gif";
    };
  }
}
