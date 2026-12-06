package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Category to banner image, as {@code BannerHelper.java:59-72} (FR-13). */
class BannerImagesTests {

  @ParameterizedTest
  @CsvSource({
    "DOGS, banner_dogs.gif",
    "CATS, banner_cats.gif",
    "REPTILES, banner_reptiles.gif",
    "BIRDS, banner_birds.gif",
    "FISH, banner_fish.gif",
    "fish, banner_fish.gif",
    "SNAKES, banner_dogs.gif"
  })
  void mapsTheCategory(String category, String image) {
    assertThat(BannerImages.forCategory(category)).isEqualTo(image);
  }
}
