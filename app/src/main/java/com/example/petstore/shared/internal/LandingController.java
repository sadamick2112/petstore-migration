package com.example.petstore.shared.internal;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * {@code /petstore/} and {@code /petstore/index.jsp} redirect to {@code main.screen} (ADR-0027).
 */
@Controller
class LandingController {

  @GetMapping({"/", "/index.jsp"})
  String landing() {
    return "redirect:/main.screen";
  }
}
