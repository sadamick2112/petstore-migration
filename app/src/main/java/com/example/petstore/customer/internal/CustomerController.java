package com.example.petstore.customer.internal;

import com.example.petstore.customer.AccountForm;
import com.example.petstore.customer.CustomerService;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.shared.CurrentLocale;
import com.example.petstore.shared.NotFoundException;
import com.example.petstore.signon.DuplicateUsernameException;
import com.example.petstore.signon.PendingRegistration;
import com.example.petstore.signon.SignOnUrls;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The account screens on the legacy URLs (design-spec §2, §3): view, edit and update (signed on
 * only, ADR-0010), and sign-up step 2. Updates are POST only (ADR-0011); a GET with an {@code
 * action} is 405. Identity comes only from the signed-on principal (NFR-25).
 */
@Controller
class CustomerController {

  private static final String VIEW = "customer/customer";
  private static final String EDIT_VIEW = "customer/edit_customer";
  private static final String CREATE_VIEW = "customer/create_customer";
  private static final String REDIRECT_ACCOUNT = "redirect:/customer.screen";
  private static final String REDIRECT_SIGNON = "redirect:" + SignOnUrls.SIGNON_SCREEN;

  // ObjectProviders keep this controller loadable in web slice tests that scan controllers but not
  // the beans behind them; each is resolved only when a request needs it (as in signon).
  private final ObjectProvider<CustomerService> customers;
  private final ObjectProvider<AccountValidator> validator;
  private final ObjectProvider<CurrentLocale> currentLocale;
  private final ObjectProvider<NewUserSignOn> newUserSignOn;
  private final RequestCache requestCache;
  private final CreateCustomerPrefill prefill;

  CustomerController(
      ObjectProvider<CustomerService> customers,
      ObjectProvider<AccountValidator> validator,
      ObjectProvider<CurrentLocale> currentLocale,
      ObjectProvider<NewUserSignOn> newUserSignOn,
      RequestCache requestCache,
      Environment env) {
    this.customers = customers;
    this.validator = validator;
    this.currentLocale = currentLocale;
    this.newUserSignOn = newUserSignOn;
    this.requestCache = requestCache;
    this.prefill = CreateCustomerPrefill.from(env);
  }

  @GetMapping("/customer.screen")
  String screen(Principal principal, Model model) {
    return view(principal, model);
  }

  @GetMapping(path = "/customer.do", params = "!action")
  String show(Principal principal, Model model) {
    return view(principal, model);
  }

  @GetMapping(path = "/customer.do", params = "action")
  String actionByGet() throws HttpRequestMethodNotSupportedException {
    throw new HttpRequestMethodNotSupportedException("GET", List.of("POST"));
  }

  @GetMapping("/update_customer.screen")
  String editForm(Principal principal, Model model) {
    CustomerView stored = stored(principal);
    model.addAllAttributes(
        AccountPage.attributes(
            "update_customer", LegacyFormFields.from(stored), stored, List.of()));
    return EDIT_VIEW;
  }

  /** {@code action=update} saves the form; any other POST just shows the account. */
  @PostMapping("/customer.do")
  String update(
      @RequestParam(name = "action", required = false) String action,
      HttpServletRequest request,
      Principal principal,
      Model model) {
    if (!"update".equals(action)) {
      return REDIRECT_ACCOUNT;
    }
    CustomerView stored = stored(principal);
    AccountForm form = LegacyFormFields.read(request::getParameter);
    Map<String, String> errors = validator.getObject().validate(form, stored);
    if (!errors.isEmpty()) {
      model.addAllAttributes(
          AccountPage.attributes(
              "update_customer", form.withCardNumber(""), stored, errors.values()));
      return EDIT_VIEW;
    }
    customers.getObject().update(principal.getName(), form);
    currentLocale.getObject().set(form.preferredLanguage());
    return REDIRECT_ACCOUNT;
  }

  /**
   * Step 2 of sign-up; with no pending registration there is nothing to create (design-spec §2).
   */
  @GetMapping("/create_customer.screen")
  String createForm(HttpServletRequest request, Model model) {
    if (PendingRegistration.from(request.getSession(false)).isEmpty()) {
      return REDIRECT_SIGNON;
    }
    model.addAllAttributes(
        AccountPage.attributes("create_customer", prefill.initialForm(), null, List.of()));
    return CREATE_VIEW;
  }

  /**
   * Creates the user and the customer in one transaction, signs on, and returns to the page first
   * requested, else {@code main.screen} (FR-39). A failure saves nothing (FR-41); a name taken
   * since step 1 shows {@code duplicate_account}.
   */
  @PostMapping("/createcustomer.do")
  String create(HttpServletRequest request, HttpServletResponse response, Model model) {
    Optional<PendingRegistration> pending = PendingRegistration.from(request.getSession(false));
    if (pending.isEmpty()) {
      return REDIRECT_SIGNON;
    }
    AccountForm form = LegacyFormFields.read(request::getParameter);
    Map<String, String> errors = validator.getObject().validate(form, null);
    if (!errors.isEmpty()) {
      model.addAllAttributes(
          AccountPage.attributes(
              "create_customer", form.withCardNumber(""), null, errors.values()));
      return CREATE_VIEW;
    }
    try {
      customers.getObject().register(pending.get(), form);
    } catch (DuplicateUsernameException e) {
      PendingRegistration.clear(request.getSession(false));
      return "signon/duplicate_account";
    }
    newUserSignOn.getObject().signOn(pending.get().username(), request, response);
    currentLocale.getObject().set(form.preferredLanguage());
    return "redirect:" + returnTarget(request, response);
  }

  private String returnTarget(HttpServletRequest request, HttpServletResponse response) {
    SavedRequest saved = requestCache.getRequest(request, response);
    requestCache.removeRequest(request, response);
    return saved == null ? SignOnUrls.DEFAULT_TARGET : saved.getRedirectUrl();
  }

  private String view(Principal principal, Model model) {
    CustomerView stored = stored(principal);
    model.addAllAttributes(
        AccountPage.attributes("customer", LegacyFormFields.from(stored), stored, List.of()));
    return VIEW;
  }

  private CustomerView stored(Principal principal) {
    return customers
        .getObject()
        .find(principal.getName())
        .orElseThrow(() -> new NotFoundException("No account for the signed-on user"));
  }
}
