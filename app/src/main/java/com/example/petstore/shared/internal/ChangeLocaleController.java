package com.example.petstore.shared.internal;

import com.example.petstore.shared.CurrentLocale;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * {@code changelocale.do?locale=xx} sets the session locale and returns to the referring known
 * screen, else {@code main.screen} (FR-15, FR-16; ADR-0018). An unknown locale becomes the default
 * (FR-14). The cart holds no prices, so it is re-priced on its next view.
 */
@Controller
class ChangeLocaleController {

  // An ObjectProvider keeps this controller loadable in web slice tests that scan controllers but
  // not the shared configuration; the bean is resolved only when a locale is actually changed.
  private final ObjectProvider<CurrentLocale> currentLocale;

  ChangeLocaleController(ObjectProvider<CurrentLocale> currentLocale) {
    this.currentLocale = currentLocale;
  }

  @GetMapping("/changelocale.do")
  ResponseEntity<Void> changeLocale(
      @RequestParam(name = "locale", required = false) String locale,
      @RequestParam(name = "referring_screen", required = false) String referringScreen,
      @RequestHeader(name = HttpHeaders.REFERER, required = false) String referer,
      HttpServletRequest request) {
    currentLocale.getObject().set(locale);
    String target = ReturnTarget.resolve(request.getContextPath(), referringScreen, referer);
    return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, target).build();
  }
}
