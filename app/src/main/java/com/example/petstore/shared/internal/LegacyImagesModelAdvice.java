package com.example.petstore.shared.internal;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Tells the templates that the local {@code legacy-images} demo is active, so {@code main.screen}
 * renders the legacy image map over {@code images/splash.gif} instead of the SVG (ADR-0025 addendum
 * 2026-12-06). Same profile as {@link LegacyImagesConfig}; without it the attribute is absent.
 */
@ControllerAdvice
@Profile(LegacyImagesConfig.PROFILE)
class LegacyImagesModelAdvice {

  @ModelAttribute("legacyImages")
  boolean legacyImages() {
    return true;
  }
}
