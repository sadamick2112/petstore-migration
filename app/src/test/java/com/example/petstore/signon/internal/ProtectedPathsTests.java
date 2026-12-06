package com.example.petstore.signon.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.testsupport.CartSliceStubs;
import com.example.petstore.testsupport.CatalogSliceStubs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** The protection rules of ADR-0010 on the filter chain, without a database. */
@WebMvcTest
@Import({SecurityConfig.class, CatalogSliceStubs.class, CartSliceStubs.class})
class ProtectedPathsTests {

  private final MockMvc mvc;

  ProtectedPathsTests(MockMvc mvc) {
    this.mvc = mvc;
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/customer.screen",
        "/customer.do",
        "/enter_order_information.screen",
        "/signon_welcome.screen",
        "/update_customer.screen"
      })
  void anAnonymousRequestIsForwardedToTheSignOnForm(String path) throws Exception {
    mvc.perform(get(path)).andExpect(forwardedUrl("/signon.screen"));
  }

  @Test
  void anAnonymousOrderPostIsForwardedToo() throws Exception {
    mvc.perform(post("/order.do").with(csrf())).andExpect(forwardedUrl("/signon.screen"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"/api/v1/account", "/api/v1/orders/1001"})
  void anAnonymousApiRequestGets401(String path) throws Exception {
    mvc.perform(get(path)).andExpect(status().isUnauthorized());
  }

  @ParameterizedTest
  @ValueSource(strings = {"/x/customer.screen", "/customer.screen/", "/x/signon_welcome.screen"})
  void nestedPathsAreNotTheProtectedPagesAndSoAre404(String path) throws Exception {
    mvc.perform(get(path)).andExpect(status().isNotFound());
  }

  @Test
  void aSignedOnUserReachesAProtectedPath() throws Exception {
    mvc.perform(get("/signon_welcome.screen").with(user("shopper"))).andExpect(status().isOk());
  }

  @Test
  void publicPagesNeedNoSignOn() throws Exception {
    mvc.perform(get("/signon.screen")).andExpect(status().isOk());
    assertThat(true).isTrue();
  }
}
