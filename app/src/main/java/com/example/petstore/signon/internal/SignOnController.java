package com.example.petstore.signon.internal;

import com.example.petstore.shared.CurrentLocale;
import com.example.petstore.signon.PendingRegistration;
import com.example.petstore.signon.SignOnUrls;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The sign-on screens and sign-up step 1 (design-spec §2, §3). Sign-on itself is the security
 * filter chain's form login. {@code signoff.do} and {@code createuser.do} are POST only (ADR-0011).
 */
@Controller
class SignOnController {

  private static final String SIGNON_VIEW = "signon/signon";

  // ObjectProviders keep this controller loadable in web slice tests that scan controllers but not
  // the beans behind them; each is resolved only when a request needs it.
  private final ObjectProvider<SignonUsers> users;
  private final ObjectProvider<CurrentLocale> currentLocale;
  private final PasswordEncoder encoder;
  private final Validator validator;
  private final SignOnPrefill prefill;

  SignOnController(
      ObjectProvider<SignonUsers> users,
      ObjectProvider<CurrentLocale> currentLocale,
      PasswordEncoder encoder,
      Validator validator,
      Environment env) {
    this.users = users;
    this.currentLocale = currentLocale;
    this.encoder = encoder;
    this.validator = validator;
    this.prefill = SignOnPrefill.from(env);
  }

  /**
   * POST is accepted too: the forward for a protected POST (such as {@code order.do}) keeps its
   * method, and the form is shown for it (FR-24).
   */
  @RequestMapping(
      path = "/signon.screen",
      method = {RequestMethod.GET, RequestMethod.POST})
  String signOn(
      Model model, @CookieValue(name = BpSignonCookie.NAME, required = false) String cookie) {
    return form(model, cookie, List.of(), "");
  }

  @GetMapping("/signon_error.screen")
  String signOnError() {
    return "signon/signon_error";
  }

  /**
   * Protected by the filter chain (FR-24); the content is the home page under the title Welcome.
   */
  @GetMapping("/signon_welcome.screen")
  String welcome() {
    return "signon/signon_welcome";
  }

  /**
   * Ends the session and opens a new one that keeps only the locale, so the cart is new (FR-33). It
   * is not Spring's {@code logout()}, which would not recreate the session.
   */
  @PostMapping("/signoff.do")
  String signOff(HttpServletRequest request) {
    CurrentLocale locale = currentLocale.getObject();
    Locale kept = locale.get();
    var session = request.getSession(false);
    if (session != null) {
      session.invalidate();
    }
    SecurityContextHolder.clearContext();
    request.getSession(true);
    locale.set(kept.toString());
    return "signon/signoff";
  }

  /**
   * Step 1 of sign-up: checks the rules, then holds the user name and password hash in the session
   * without saving anything (ADR-0009, FR-37 to FR-39). A user name that exists shows {@code
   * duplicate_account} and leaves an earlier pending registration as it is.
   */
  @PostMapping("/createuser.do")
  Object createUser(
      @RequestParam(name = "j_username", required = false) String username,
      @RequestParam(name = "j_password", required = false) String password,
      @RequestParam(name = "j_password_2", required = false) String repeat,
      @CookieValue(name = BpSignonCookie.NAME, required = false) String cookie,
      Model model,
      HttpServletRequest request,
      HttpServletResponse response)
      throws ServletException, IOException {
    SignUpForm form = new SignUpForm(username, password, repeat);
    List<String> errors =
        validator.validate(form).stream()
            .map(ConstraintViolation::getMessage)
            .distinct()
            .sorted()
            .toList();
    if (!errors.isEmpty()) {
      return form(model, cookie, errors, username == null ? "" : username);
    }
    if (users.getObject().exists(username)) {
      return "signon/duplicate_account";
    }
    new PendingRegistration(username, encoder.encode(password)).saveTo(request.getSession());
    // Step 2 is the customer module's screen. The forward keeps the URL as in legacy; it is a GET
    // because the target screen is.
    request
        .getRequestDispatcher(SignOnUrls.CREATE_CUSTOMER_SCREEN)
        .forward(new GetRequest(request), response);
    return null;
  }

  private String form(Model model, String cookie, List<String> errors, String signUpUsername) {
    String remembered = BpSignonCookie.read(cookie);
    model.addAttribute("signOnUsername", prefill.username(remembered));
    model.addAttribute("signOnPassword", prefill.password(remembered));
    model.addAttribute("rememberChecked", prefill.rememberChecked(remembered));
    model.addAttribute("signUpErrors", errors);
    model.addAttribute("signUpUsername", signUpUsername);
    return SIGNON_VIEW;
  }

  /** The same request seen as a GET, for the forward to a GET-only screen. */
  private static final class GetRequest extends HttpServletRequestWrapper {

    GetRequest(HttpServletRequest request) {
      super(request);
    }

    @Override
    public String getMethod() {
      return "GET";
    }
  }
}
