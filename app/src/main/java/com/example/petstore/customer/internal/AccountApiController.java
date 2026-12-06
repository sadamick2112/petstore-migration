package com.example.petstore.customer.internal;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.CustomerService;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.shared.CurrentLocale;
import com.example.petstore.shared.NotFoundException;
import java.security.Principal;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/v1/account} (design-spec §4, ADR-0004): the same account, rules and session as the
 * screens. Both calls need sign-on and, for PUT, the CSRF header (the filter chain, ADR-0010). The
 * card number is masked on read, and an empty one on write keeps the stored one (FR-44, FR-45).
 * Invalid input is a {@link org.springframework.validation.BindException}, which the shared REST
 * handler turns into 400 with {@code fields}.
 */
@RestController
@RequestMapping("/api/v1/account")
class AccountApiController {

  // ObjectProviders keep this controller loadable in web slice tests (see CustomerController).
  private final ObjectProvider<CustomerService> customers;
  private final ObjectProvider<AccountValidator> validator;
  private final ObjectProvider<CurrentLocale> currentLocale;

  AccountApiController(
      ObjectProvider<CustomerService> customers,
      ObjectProvider<AccountValidator> validator,
      ObjectProvider<CurrentLocale> currentLocale) {
    this.customers = customers;
    this.validator = validator;
    this.currentLocale = currentLocale;
  }

  @GetMapping
  AccountForm get(Principal principal) {
    return asBody(stored(principal));
  }

  @PutMapping
  AccountForm put(@RequestBody AccountForm form, Principal principal) throws Exception {
    CustomerView stored = stored(principal);
    Map<String, String> errors = validator.getObject().validate(form, stored);
    if (!errors.isEmpty()) {
      throw AccountErrors.toBindException(form, errors);
    }
    customers.getObject().update(principal.getName(), form);
    currentLocale.getObject().set(form.preferredLanguage());
    return asBody(stored(principal));
  }

  /** The {@code Account} of the API: the form shape, with the masked card number. */
  private static AccountForm asBody(CustomerView view) {
    return new AccountForm(
        view.contact(),
        view.maskedCardNumber(),
        view.cardType(),
        view.expiryMonth(),
        view.expiryYear(),
        view.profile().preferredLanguage(),
        view.profile().favoriteCategory(),
        view.profile().myList(),
        view.profile().banner());
  }

  private CustomerView stored(Principal principal) {
    return customers
        .getObject()
        .find(principal.getName())
        .orElseThrow(() -> new NotFoundException("No account for the signed-on user"));
  }
}
