package com.example.petstore.contract.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.BaseMessages;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.contract.support.Pages.Form;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Account fixes: FR-25 [update_customer.screen] (ADR-0010), FR-39 and FR-40 (ADR-0009), FR-44 and
 * FR-45 (ADR-0013), FR-46, FR-47 and FR-48 (ADR-0016).
 *
 * <p>Legacy: {@code P/docroot/WEB-INF/signon-config.xml:50-79} (update_customer.screen not
 * protected, AUD-6), {@code CustomerEJBAction.java:84-110}, {@code
 * CreateUserFlowHandler.java:64-69}, {@code CreateUserHTMLAction.java:76-87}, {@code
 * CustomerHTMLAction.java:140-264}, {@code P/docroot/customer.jsp:131-133} and {@code
 * edit_customer.jsp:212-218} (full card number, AUD-18), {@code create_customer.jsp:144-172},
 * {@code edit_customer.jsp:230-263}. Seed: {@code P/docroot/populate/Populate-UTF8.xml} (j2ee
 * :116-142, card 123456789 :133; j2ee-ja card type VISA :163, expiry 04/04 :164).
 */
@Tag("customer")
@Tag("deviation")
class AccountFixesContractTest extends CustomerContract {

  AccountFixesContractTest(MockMvc mvc) {
    super(mvc);
  }

  @Test
  @DisplayName("[FR-25][ADR-0010] update_customer.screen needs sign-on, then returns to it")
  void editNeedsSignOn() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    mvc.perform(get("/update_customer.screen").session(session))
        .andExpect(status().isOk())
        .andExpect(forwardedUrl("/signon.screen"));

    MvcResult result = signOn(session, "j2ee", DEMO_PASSWORD);

    assertThat(redirectPath(result)).isEqualTo("/petstore/update_customer.screen");
  }

  @Test
  @DisplayName("[FR-39][ADR-0009] sign-up creates and signs on the user, then goes to main.screen")
  void signUpSignsOnAndGoesToMain() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    createUser(session, "signup1", NEW_PASSWORD, NEW_PASSWORD).andExpect(status().isOk());

    MvcResult result =
        createCustomer(session, newAccount()).andExpect(status().isFound()).andReturn();

    assertThat(redirectPath(result)).isEqualTo("/petstore/main.screen");
    assertThat(Pages.text(page(get("/customer.screen").session(session), status().isOk())))
        .contains("Newfamily", "1 Test Street");
    // The user exists: a new session can sign on with the chosen password.
    assertThat(redirectPath(signOn(sessionIn("en_US"), "signup1", NEW_PASSWORD)))
        .isNotEqualTo("/petstore/signon_error.screen");
  }

  @Test
  @DisplayName("[FR-39][ADR-0009] sign-up returns to the page first requested")
  void signUpReturnsToTheSavedRequest() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    mvc.perform(get("/customer.screen").session(session)).andExpect(forwardedUrl("/signon.screen"));
    createUser(session, "signup2", NEW_PASSWORD, NEW_PASSWORD).andExpect(status().isOk());

    MvcResult result =
        createCustomer(session, newAccount()).andExpect(status().isFound()).andReturn();

    assertThat(redirectPath(result)).isEqualTo("/petstore/customer.screen");
  }

  @Test
  @DisplayName("[FR-39][ADR-0009] abandoning sign-up after createuser.do leaves no user")
  void abandonedSignUpLeavesNoUser() throws Exception {
    createUser(sessionIn("en_US"), "abandon1", NEW_PASSWORD, NEW_PASSWORD)
        .andExpect(status().isOk());

    assertThat(redirectPath(signOn(sessionIn("en_US"), "abandon1", NEW_PASSWORD)))
        .isEqualTo("/petstore/signon_error.screen");
  }

  @Test
  @DisplayName("[FR-39][ADR-0009] create_customer.screen without a pending sign-up goes to sign-on")
  void createCustomerScreenNeedsAPendingSignUp() throws Exception {
    // design-spec §2: "with no pending registration, 302 → signon.screen".
    MvcResult result =
        mvc.perform(get("/create_customer.screen").session(sessionIn("en_US")))
            .andExpect(status().isFound())
            .andReturn();

    assertThat(redirectPath(result)).isEqualTo("/petstore/signon.screen");
  }

  @Test
  @DisplayName("[FR-40][ADR-0009] the AUD-2 sequence cannot sign on as another user")
  void aud2SequenceCannotTakeOverAnotherAccount() throws Exception {
    // AUD-2 trace: register, createuser.do with another user's name, createcustomer.do.
    MockHttpSession session = sessionIn("en_US");
    createUser(session, "aud2user", NEW_PASSWORD, NEW_PASSWORD).andExpect(status().isOk());
    createUser(session, "j2ee", NEW_PASSWORD, NEW_PASSWORD).andExpect(status().isOk());
    createCustomer(session, newAccount()).andExpect(status().isFound());

    // ADR-0009 addendum: the duplicate attempt keeps the pending sign-up of aud2user, so the
    // session ends signed on as aud2user with its own account, never as j2ee (Populate-UTF8.xml:122
    // street, :119 family name ABC).
    String text = Pages.text(page(get("/customer.screen").session(session), status().isOk()));
    assertThat(text).contains("Newfamily", "1 Test Street").doesNotContain("1234 Anywhere Street");
    assertThat(redirectPath(signOn(sessionIn("en_US"), "aud2user", NEW_PASSWORD)))
        .isNotEqualTo("/petstore/signon_error.screen");
    // j2ee still signs on with its own (demo) password, which was not replaced.
    assertThat(redirectPath(signOn(sessionIn("en_US"), "j2ee", DEMO_PASSWORD)))
        .isNotEqualTo("/petstore/signon_error.screen");
  }

  @Test
  @DisplayName("[FR-44][ADR-0013] the card number is shown masked on customer.screen")
  void cardMaskedOnView() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee", DEMO_PASSWORD);

    String html = page(get("/customer.screen").session(session), status().isOk());

    // 123456789 (Populate-UTF8.xml:133) -> **** + last 4.
    assertThat(Pages.text(html)).contains("****6789");
    assertThat(html).doesNotContain("123456789");
  }

  @Test
  @DisplayName("[FR-44][ADR-0013] the edit form leaves the number empty with the masked hint")
  void cardMaskedOnEdit() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee", DEMO_PASSWORD);

    String html = page(get("/update_customer.screen").session(session), status().isOk());

    assertThat(editForm(html).fields()).containsEntry("credit_card_number", "");
    assertThat(Pages.text(html)).contains("****6789");
    assertThat(html).doesNotContain("123456789");
  }

  @Test
  @DisplayName("[FR-45][ADR-0013] an empty card number keeps the stored one")
  void emptyNumberKeeps() throws Exception {
    MockHttpSession session = signUp("en_US", "cardkeep1", newAccount());
    Map<String, String> edit = new LinkedHashMap<>(newAccount());
    edit.put("credit_card_number", "");

    updateAccount(session, edit).andExpect(status().isFound());

    // newAccount() card 4111 1111 1111 1111 -> ****1111.
    assertThat(Pages.text(page(get("/customer.screen").session(session), status().isOk())))
        .contains("****1111");
  }

  @Test
  @DisplayName("[FR-45][ADR-0013] a new card number replaces the stored one")
  void newNumberReplaces() throws Exception {
    MockHttpSession session = signUp("en_US", "cardnew1", newAccount());
    Map<String, String> edit = new LinkedHashMap<>(newAccount());
    edit.put("credit_card_number", "5500-0000-0000-0004");

    updateAccount(session, edit).andExpect(status().isFound());

    String text = Pages.text(page(get("/customer.screen").session(session), status().isOk()));
    assertThat(text).contains("****0004").doesNotContain("****1111");
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-46][ADR-0016] a missing required field re-renders create with values kept")
  @CsvSource({
    "family_name_a, contact.familyName.required",
    "given_name_a, contact.givenName.required",
    "address_1_a, contact.street1.required",
    "city_a, contact.city.required",
    "state_or_province_a, contact.state.required",
    "postal_code_a, contact.zip.required",
    "telephone_number_a, contact.phone.required"
  })
  void missingRequiredFieldOnCreate(String field, String errorKey) throws Exception {
    // CustomerHTMLAction.java:182-252 required contact fields (AUD-40).
    MockHttpSession session = sessionIn("en_US");
    createUser(session, "req-" + field.substring(0, 6), NEW_PASSWORD, NEW_PASSWORD)
        .andExpect(status().isOk());
    Map<String, String> account = new LinkedHashMap<>(newAccount());
    account.put(field, "");

    String html =
        Pages.body(createCustomer(session, account).andExpect(status().isOk()).andReturn());

    Map<String, String> kept = createForm(html).fields();
    String other = field.equals("city_a") ? "postal_code_a" : "city_a";
    assertThat(kept).containsEntry(other, newAccount().get(other));
    // ADR-0016 addendum: the field error is the English base text in en_US.
    assertThat(Pages.text(html)).contains(BaseMessages.get(errorKey));
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("[FR-46][ADR-0016] a missing required field re-renders edit and changes nothing")
  @CsvSource({
    "family_name_a, contact.familyName.required",
    "telephone_number_a, contact.phone.required"
  })
  void missingRequiredFieldOnEdit(String field, String errorKey) throws Exception {
    MockHttpSession session = signUp("en_US", "reqedit-" + field.substring(0, 4), newAccount());
    Map<String, String> edit = new LinkedHashMap<>(newAccount());
    edit.put("credit_card_number", "");
    edit.put("city_a", "Othercity");
    edit.put(field, "");

    String html = Pages.body(updateAccount(session, edit).andExpect(status().isOk()).andReturn());

    assertThat(editForm(html).fields()).containsEntry("city_a", "Othercity");
    assertThat(Pages.text(html)).contains(BaseMessages.get(errorKey));
    assertThat(Pages.text(page(get("/customer.screen").session(session), status().isOk())))
        .contains("Testville")
        .doesNotContain("Othercity");
  }

  @ParameterizedTest(name = "{0} = {1}")
  @DisplayName("[FR-47][ADR-0016] each card field is validated")
  @CsvSource({
    "credit_card_number, 12ab-34cd-56ef, card.number.format",
    "credit_card_number, 1234, card.number.format",
    "credit_card_type, Platinum Card, card.type.invalid",
    "credit_card_expiry_month, 13, card.expiryMonth.invalid",
    "credit_card_expiry_year, 2010, card.expiryYear.invalid"
  })
  void cardFieldsAreValidated(String field, String value, String errorKey) throws Exception {
    // CustomerHTMLAction.java:140-178 (AUD-41); lists: design-spec §8, ADR-0016 addendum.
    MockHttpSession session =
        signUp(
            "en_US",
            "card-" + field.replace("credit_card_", "").substring(0, 3) + value.length(),
            newAccount());
    Map<String, String> edit = new LinkedHashMap<>(newAccount());
    edit.put("city_a", "Othercity");
    edit.put(field, value);

    String html = Pages.body(updateAccount(session, edit).andExpect(status().isOk()).andReturn());

    assertThat(editForm(html)).isNotNull();
    assertThat(Pages.text(html)).contains(BaseMessages.get(errorKey));
    assertThat(Pages.text(page(get("/customer.screen").session(session), status().isOk())))
        .doesNotContain("Othercity");
  }

  @Test
  @DisplayName("[FR-47][ADR-0016] a card number with spaces or dashes is accepted")
  void cardNumberWithSeparatorsIsAccepted() throws Exception {
    MockHttpSession session = signUp("en_US", "cardsep1", newAccount());
    Map<String, String> edit = new LinkedHashMap<>(newAccount());
    edit.put("credit_card_number", "5500 0000-0000 0004");

    updateAccount(session, edit).andExpect(status().isFound());

    assertThat(Pages.text(page(get("/customer.screen").session(session), status().isOk())))
        .contains("****0004");
  }

  @Test
  @DisplayName("[FR-48][ADR-0016] create offers the shared option lists")
  void createOptionLists() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    String html =
        Pages.body(
            createUser(session, "options1", NEW_PASSWORD, NEW_PASSWORD)
                .andExpect(status().isOk())
                .andReturn());

    assertOptionLists(html);
  }

  @Test
  @DisplayName("[FR-48][ADR-0016] edit shows a stored value outside the lists selected")
  void editShowsStoredValuesSelected() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee-ja", DEMO_PASSWORD);

    String html = page(get("/update_customer.screen").session(session), status().isOk());

    // j2ee-ja: card type VISA (:163), expiry 04/04 (:164): both outside the lists.
    assertThat(Pages.options(html, "credit_card_type")).contains("VISA");
    assertThat(Pages.selected(html, "credit_card_type")).contains("VISA");
    assertThat(Pages.selected(html, "credit_card_expiry_month")).contains("04");
    assertThat(Pages.selected(html, "credit_card_expiry_year")).contains("04");
    assertThat(Pages.options(html, "credit_card_expiry_year"))
        .contains("2001", "2002", "2003", "2004", "2005", "04");
  }

  @Test
  @DisplayName("[FR-48][ADR-0016] a stored value outside the lists is kept on resubmit")
  void storedValuesAreKeptOnResubmit() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee", DEMO_PASSWORD);

    // j2ee's stored values, unchanged: state CA and expiry year 04 are outside the lists.
    updateAccount(session, J2EE_ACCOUNT).andExpect(status().isFound());

    String text = Pages.text(page(get("/customer.screen").session(session), status().isOk()));
    assertThat(text).contains("Meow Card", "Palo Alto");
    assertThat(Pattern.compile("\\bCA\\b").matcher(text).find()).as("stored state CA").isTrue();
    assertThat(Pattern.compile("04\\s*/\\s*04").matcher(text).find()).isTrue();
  }

  private static void assertOptionLists(String html) {
    // ADR-0016 addendum "option lists"; create_customer.jsp:144-172, edit_customer.jsp:230-263.
    assertThat(Pages.options(html, "credit_card_type"))
        .containsExactly("Java(TM) Card", "Duke Express", "Meow Card");
    assertThat(Pages.options(html, "credit_card_expiry_month"))
        .containsExactly("01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12");
    assertThat(Pages.options(html, "credit_card_expiry_year"))
        .containsExactly("2001", "2002", "2003", "2004", "2005");
  }

  private static Form createForm(String html) {
    return form(html, "/createcustomer.do");
  }

  private static Form editForm(String html) {
    return form(html, "/customer.do");
  }

  private static Form form(String html, String action) {
    List<Form> forms = Pages.forms(html).stream().filter(f -> f.action().endsWith(action)).toList();
    if (forms.isEmpty()) {
      throw new AssertionError("No form posting to " + action);
    }
    return forms.get(0);
  }
}
