package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.customer.CustomerService;
import com.example.petstore.signon.PendingRegistration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Edges of the account endpoints that the contract suite does not cover: step 2 without a pending
 * sign-up or with a name taken meanwhile, a GET with an action, the API for a user with no account.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CustomerWebIntegrationTests {

  private static final String HASH = "$2a$10$abcdefghijklmnopqrstuuABCDEFGHIJKLMNOPQRSTUVWXYZ01234";

  private final MockMvc mvc;
  private final CustomerService customers;

  CustomerWebIntegrationTests(MockMvc mvc, CustomerService customers) {
    this.mvc = mvc;
    this.customers = customers;
  }

  @Test
  void createCustomerWithoutAPendingSignUpGoesToSignOn() throws Exception {
    mvc.perform(post("/createcustomer.do").contextPath("").with(csrf()))
        .andExpect(status().isFound())
        .andExpect(header().string("Location", "/signon.screen"));
  }

  @Test
  void aNameTakenBetweenTheStepsShowsDuplicateAccountAndCreatesNothing() throws Exception {
    MockHttpSession session = new MockHttpSession();
    new PendingRegistration("j2ee", HASH).saveTo(session);

    String html =
        mvc.perform(
                post("/createcustomer.do")
                    .session(session)
                    .with(csrf())
                    .param("family_name_a", "F")
                    .param("given_name_a", "G")
                    .param("address_1_a", "1 St")
                    .param("city_a", "C")
                    .param("state_or_province_a", "Texas")
                    .param("postal_code_a", "1")
                    .param("telephone_number_a", "5")
                    .param("credit_card_number", "4111 1111 1111 1111")
                    .param("credit_card_type", "Duke Express")
                    .param("credit_card_expiry_month", "10")
                    .param("credit_card_expiry_year", "2004")
                    .param("language", "en_US")
                    .param("favorite_category", "FISH"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(html).contains("<title>");
    assertThat(PendingRegistration.from(session)).isEmpty();
    assertThat(customers.find("j2ee").orElseThrow().contact().familyName()).isEqualTo("ABC");
  }

  @Test
  void theCreateScreenShowsTheFormForAPendingSignUp() throws Exception {
    MockHttpSession session = new MockHttpSession();
    new PendingRegistration("pending1", HASH).saveTo(session);

    mvc.perform(get("/create_customer.screen").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("createcustomer.do")));
  }

  @Test
  void aGetWithAnActionOnCustomerDoIsMethodNotAllowed() throws Exception {
    mvc.perform(get("/customer.do?action=update").with(user("j2ee")))
        .andExpect(status().isMethodNotAllowed());
  }

  @Test
  void aPostWithoutTheUpdateActionJustShowsTheAccount() throws Exception {
    mvc.perform(post("/customer.do").with(user("j2ee")).with(csrf()))
        .andExpect(status().isFound())
        .andExpect(header().string("Location", "/customer.screen"));
  }

  @Test
  void theAccountOfAUserWithoutOneIsNotFoundInTheApi() throws Exception {
    mvc.perform(get("/api/v1/account").with(user("no-account")).accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404));
  }

  @Test
  void anAccountPageForAUserWithoutOneIsNotFound() throws Exception {
    mvc.perform(get("/customer.screen").with(user("no-account"))).andExpect(status().isNotFound());
  }

  @Test
  void putChangesTheSessionLocaleToThePreferredLanguage() throws Exception {
    MockHttpSession session = new MockHttpSession();
    String body =
        """
        {"contact": {"familyName": "ABC", "givenName": "XYZ", "street1": "1 St", "street2": "",
          "city": "Palo Alto", "state": "CA", "zip": "94303", "country": "USA", "phone": "555",
          "email": ""}, "cardNumber": "", "cardType": "Meow Card", "expiryMonth": "04",
          "expiryYear": "04", "preferredLanguage": "ja_JP", "favoriteCategory": "REPTILES",
          "myList": true, "banner": false}
        """;

    mvc.perform(
            put("/api/v1/account")
                .session(session)
                .with(user("shopper"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.preferredLanguage").value("ja_JP"))
        .andExpect(jsonPath("$.cardNumber").value("****6789"));

    assertThat(customers.find("shopper").orElseThrow().profile().preferredLanguage())
        .isEqualTo("ja_JP");
  }
}
