package com.example.petstore.contract.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.FixedTestBeans;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FR-75 [account]: {@code /api/v1/account} (design-spec §4: Account, ContactInfo; auth) shares the
 * session sign-on, answers 401 JSON when anonymous, needs {@code X-CSRF-TOKEN} to write, masks the
 * card number and keeps it when empty, and returns 400 with {@code fields} on invalid input.
 *
 * <p>Legacy had no API ({@code P/docroot/WEB-INF/web.xml:91-158}); deviation (ADR-0004). j2ee's
 * account: {@code P/docroot/populate/Populate-UTF8.xml:116-142} (card 123456789 :133).
 */
@Tag("customer")
@Tag("deviation")
class AccountApiContractTest extends CustomerContract {

  private static final String VALID_ACCOUNT =
      """
      {"contact": {"familyName": "Apifamily", "givenName": "Ada", "street1": "1 Test Street",
        "street2": "", "city": "Testville", "state": "California", "zip": "94000",
        "country": "USA", "phone": "555-000-0000", "email": "ada@example.com"},
       "cardNumber": "", "cardType": "Duke Express", "expiryMonth": "10", "expiryYear": "2004",
       "preferredLanguage": "en_US", "favoriteCategory": "FISH", "myList": true, "banner": true}
      """;

  AccountApiContractTest(MockMvc mvc) {
    super(mvc);
  }

  private DocumentContext json(MockHttpServletRequestBuilder request, ResultMatcher expected)
      throws Exception {
    String body =
        mvc.perform(request.accept(MediaType.APPLICATION_JSON))
            .andExpect(expected)
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    return JsonPath.parse(body.isEmpty() ? "{}" : body);
  }

  private String apiToken(MockHttpSession session) throws Exception {
    return json(get("/api/v1/csrf").session(session), status().isOk()).read("$.token");
  }

  private MockHttpServletRequestBuilder put(String body) {
    return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
            CONTEXT_PATH + "/api/v1/account")
        .contextPath(CONTEXT_PATH)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body);
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] an anonymous account call is a JSON 401")
  void anonymousIs401() throws Exception {
    DocumentContext error =
        json(get("/api/v1/account").session(new MockHttpSession()), status().isUnauthorized());

    assertThat(error.read("$.status", Integer.class)).isEqualTo(401);
    assertThat(error.read("$.correlationId", String.class))
        .isEqualTo(FixedTestBeans.CORRELATION_ID);
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] the signed-on account is returned with the card masked")
  void returnsTheAccount() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee", DEMO_PASSWORD);

    DocumentContext account = json(get("/api/v1/account").session(session), status().isOk());

    assertThat(account.read("$.contact.familyName", String.class)).isEqualTo("ABC");
    assertThat(account.read("$.contact.city", String.class)).isEqualTo("Palo Alto");
    assertThat(account.read("$.cardNumber", String.class)).isEqualTo("****6789");
    assertThat(account.read("$.cardType", String.class)).isEqualTo("Meow Card");
    assertThat(account.read("$.preferredLanguage", String.class)).isEqualTo("en_US");
    assertThat(account.read("$.favoriteCategory", String.class)).isEqualTo("REPTILES");
    assertThat(account.read("$.myList", Boolean.class)).isTrue();
    assertThat(account.read("$.banner", Boolean.class)).isFalse();
    assertThat(account.jsonString()).doesNotContain("123456789");
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] PUT saves the account and an empty card number keeps the card")
  void putSaves() throws Exception {
    MockHttpSession session = signUp("en_US", "apiuser1", newAccount());

    json(
        put(VALID_ACCOUNT).session(session).header(Csrf.HEADER, apiToken(session)),
        status().isOk());

    DocumentContext account = json(get("/api/v1/account").session(session), status().isOk());
    assertThat(account.read("$.contact.familyName", String.class)).isEqualTo("Apifamily");
    // newAccount() card 4111 1111 1111 1111 kept.
    assertThat(account.read("$.cardNumber", String.class)).isEqualTo("****1111");
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] an invalid account is a 400 with fields and changes nothing")
  void invalidIs400() throws Exception {
    MockHttpSession session = signUp("en_US", "apiuser2", newAccount());
    String invalid = VALID_ACCOUNT.replace("\"familyName\": \"Apifamily\"", "\"familyName\": \"\"");

    DocumentContext error =
        json(
            put(invalid).session(session).header(Csrf.HEADER, apiToken(session)),
            status().isBadRequest());

    Map<String, Object> fields = error.read("$.fields");
    assertThat(fields).isNotEmpty();
    assertThat(
            json(get("/api/v1/account").session(session), status().isOk())
                .read("$.contact.familyName", String.class))
        .isEqualTo("Newfamily");
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] PUT without X-CSRF-TOKEN gets 403")
  void putWithoutCsrfIs403() throws Exception {
    MockHttpSession session = signUp("en_US", "apiuser3", newAccount());

    json(put(VALID_ACCOUNT).session(session), status().isForbidden());

    assertThat(
            json(get("/api/v1/account").session(session), status().isOk())
                .read("$.contact.familyName", String.class))
        .isEqualTo("Newfamily");
  }
}
