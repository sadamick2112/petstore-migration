package com.example.petstore.shared.internal;

import java.util.List;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Adds the {@code shared} layout attributes to every controller's model (design-spec §1). */
@ControllerAdvice
class LayoutAdvice {

  @ModelAttribute("signedOn")
  boolean signedOn() {
    return LayoutAttributes.signedOn();
  }

  @ModelAttribute("localeLinks")
  List<LocaleLink> localeLinks() {
    return LayoutAttributes.LOCALE_LINKS;
  }
}
