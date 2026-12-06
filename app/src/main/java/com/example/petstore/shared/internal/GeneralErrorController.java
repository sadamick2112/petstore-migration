package com.example.petstore.shared.internal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * {@code general_error.screen} is a reachable screen (design-spec §2). Reached directly there is no
 * error to report, so it shows the generic page with the current correlation ID.
 */
@Controller
class GeneralErrorController {

  @GetMapping("/general_error.screen")
  String generalError(Model model) {
    model.addAttribute("correlationId", ErrorSupport.correlationId());
    return "shared/general_error";
  }
}
