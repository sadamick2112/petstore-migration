package com.example.petstore.contract.customer;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.ContractTestBase;
import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.Pages;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Browser-like steps for the {@code customer} slice. Form field names are the legacy names
 * (design-spec §8, owner decision 2026-12-05; {@code P/docroot/create_customer.jsp}, {@code
 * edit_customer.jsp}).
 */
abstract class CustomerContract extends ContractTestBase {

  /**
   * DEMO VALUE ONLY: the legacy demo password ({@code P/docroot/populate/Populate-UTF8.xml:72-84}).
   */
  static final String DEMO_PASSWORD = "j2ee";

  /** A test-only password for accounts the tests create; not a real credential. */
  static final String NEW_PASSWORD = "pw-for-tests";

  /** The legacy seed account of {@code j2ee} ({@code Populate-UTF8.xml:116-142}). */
  static final Map<String, String> J2EE_ACCOUNT = j2eeAccount();

  CustomerContract(MockMvc mvc) {
    super(mvc);
  }

  private static Map<String, String> j2eeAccount() {
    Map<String, String> f = new LinkedHashMap<>();
    f.put("family_name_a", "ABC"); // :119
    f.put("given_name_a", "XYZ"); // :120
    f.put("address_1_a", "1234 Anywhere Street"); // :122
    f.put("address_2_a", "Unit 555"); // :123
    f.put("city_a", "Palo Alto"); // :124
    f.put("state_or_province_a", "CA"); // :125 (stored value, not in the list)
    f.put("postal_code_a", "94303"); // :126
    f.put("country_a", "USA"); // :127
    f.put("email_a", "aaa@bbb.ccc"); // :129
    f.put("telephone_number_a", "555-555-5555"); // :130
    f.put("credit_card_number", ""); // empty keeps the stored 123456789 (:133), ADR-0013
    f.put("credit_card_type", "Meow Card"); // :134
    f.put("credit_card_expiry_month", "04"); // :135 "04/04"
    f.put("credit_card_expiry_year", "04"); // :135 (stored value, not in the list)
    f.put("language", "en_US"); // :139
    f.put("favorite_category", "REPTILES"); // :140
    f.put("mylist_on", "on"); // :141 true
    return Map.copyOf(f); // banner false (:142): banners_on absent
  }

  /** A valid account for a new user; test values chosen to differ from every seed account. */
  static Map<String, String> newAccount() {
    Map<String, String> f = new LinkedHashMap<>();
    f.put("family_name_a", "Newfamily");
    f.put("given_name_a", "Ada");
    f.put("address_1_a", "1 Test Street");
    f.put("address_2_a", "");
    f.put("city_a", "Testville");
    f.put("state_or_province_a", "California");
    f.put("postal_code_a", "94000");
    f.put("country_a", "USA");
    f.put("email_a", "ada@example.com");
    f.put("telephone_number_a", "555-000-0000");
    f.put("credit_card_number", "4111 1111 1111 1111");
    f.put("credit_card_type", "Duke Express");
    f.put("credit_card_expiry_month", "10");
    f.put("credit_card_expiry_year", "2004");
    f.put("language", "en_US");
    f.put("favorite_category", "FISH");
    f.put("mylist_on", "on");
    f.put("banners_on", "on");
    return f;
  }

  MockHttpSession sessionIn(String locale) throws Exception {
    MockHttpSession session = new MockHttpSession();
    mvc.perform(get("/changelocale.do?locale={locale}", locale).session(session))
        .andExpect(status().isFound());
    return session;
  }

  String page(MockHttpServletRequestBuilder request, ResultMatcher expected) throws Exception {
    return Pages.body(
        mvc.perform(request.accept(MediaType.TEXT_HTML)).andExpect(expected).andReturn());
  }

  String csrf(MockHttpSession session) throws Exception {
    return Csrf.tokenIn(page(get("/signon.screen").session(session), status().isOk()));
  }

  MvcResult signOn(MockHttpSession session, String user, String password) throws Exception {
    return mvc.perform(
            post("/j_signon_check")
                .session(session)
                .param("j_username", user)
                .param("j_password", password)
                .param(Csrf.PARAMETER, csrf(session)))
        .andExpect(status().isFound())
        .andReturn();
  }

  /** Sign-up step 1 ({@code createuser.do}); design-spec §3: renders create_customer (200). */
  ResultActions createUser(MockHttpSession session, String user, String password, String repeat)
      throws Exception {
    return mvc.perform(
        post("/createuser.do")
            .session(session)
            .param("j_username", user)
            .param("j_password", password)
            .param("j_password_2", repeat)
            .param(Csrf.PARAMETER, csrf(session))
            .accept(MediaType.TEXT_HTML));
  }

  /** POST a form with the session's token. */
  ResultActions postForm(MockHttpSession session, String path, Map<String, String> fields)
      throws Exception {
    MockHttpServletRequestBuilder request =
        post(path).session(session).param(Csrf.PARAMETER, csrf(session));
    fields.forEach(request::param);
    return mvc.perform(request.accept(MediaType.TEXT_HTML));
  }

  /** Sign-up step 2 ({@code createcustomer.do}). */
  ResultActions createCustomer(MockHttpSession session, Map<String, String> fields)
      throws Exception {
    return postForm(session, "/createcustomer.do", fields);
  }

  /** {@code customer.do action=update}. */
  ResultActions updateAccount(MockHttpSession session, Map<String, String> fields)
      throws Exception {
    Map<String, String> all = new LinkedHashMap<>(fields);
    all.put("action", "update");
    return postForm(session, "/customer.do", all);
  }

  /** Signs up a new user with the given account; the session ends signed on as that user. */
  MockHttpSession signUp(String locale, String user, Map<String, String> account) throws Exception {
    MockHttpSession session = sessionIn(locale);
    createUser(session, user, NEW_PASSWORD, NEW_PASSWORD).andExpect(status().isOk());
    createCustomer(session, account).andExpect(status().isFound());
    return session;
  }

  static String redirectPath(MvcResult result) {
    String location = result.getResponse().getHeader(HttpHeaders.LOCATION);
    if (location == null) {
      throw new AssertionError("No Location header");
    }
    return java.net.URI.create(location).getPath();
  }
}
