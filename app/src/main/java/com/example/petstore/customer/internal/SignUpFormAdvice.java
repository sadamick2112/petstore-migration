package com.example.petstore.customer.internal;

import java.util.List;
import org.springframework.core.env.Environment;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Gives the {@code signon} controllers the data of the {@code create_customer} view, which {@code
 * createuser.do} renders directly after step 1 (FR-35; design-spec §2). The advice only supplies
 * the starting form and option lists; {@code signon} names the view and nothing else of this
 * module.
 */
@ControllerAdvice(basePackages = "com.example.petstore.signon.internal")
class SignUpFormAdvice {

  private final CreateCustomerPrefill prefill;

  SignUpFormAdvice(Environment env) {
    this.prefill = CreateCustomerPrefill.from(env);
  }

  @ModelAttribute
  void addTo(Model model) {
    model.addAllAttributes(
        AccountPage.attributes("create_customer", prefill.initialForm(), null, List.of()));
  }
}
