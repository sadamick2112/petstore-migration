package com.example.petstore.signon.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.testsupport.CartSliceStubs;
import com.example.petstore.testsupport.CatalogSliceStubs;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** The single filter chain (design-spec §9): anonymous access allowed, CSRF checked first. */
@WebMvcTest
@Import({SecurityConfig.class, CatalogSliceStubs.class, CartSliceStubs.class})
class SecurityConfigTests {

  private final MockMvc mvc;

  SecurityConfigTests(MockMvc mvc) {
    this.mvc = mvc;
  }

  @Test
  void anonymousGetOfAnUnprotectedPathIsNotChallenged() throws Exception {
    mvc.perform(get("/no-such.screen")).andExpect(status().isNotFound());
  }

  @Test
  void postWithoutCsrfTokenIsForbidden() throws Exception {
    mvc.perform(post("/no-such.do")).andExpect(status().isForbidden());
  }

  @Test
  void postWithCsrfTokenReachesRouting() throws Exception {
    mvc.perform(post("/no-such.do").with(csrf())).andExpect(status().isNotFound());
  }

  @Test
  void sessionTokenIsAcceptedFromTheXCsrfTokenHeader() throws Exception {
    MvcResult page = mvc.perform(get("/no-such.screen")).andReturn();
    CsrfToken token = (CsrfToken) page.getRequest().getAttribute(CsrfToken.class.getName());
    String value = token.getToken();
    MockHttpSession session = (MockHttpSession) page.getRequest().getSession(false);

    assertThat(token.getHeaderName()).isEqualTo("X-CSRF-TOKEN");
    assertThat(session).isNotNull();
    mvc.perform(post("/no-such.do").session(session).header("X-CSRF-TOKEN", value))
        .andExpect(status().isNotFound());
  }

  @Test
  void csrfTokenIsNotIssuedAsACookie() throws Exception {
    MvcResult page = mvc.perform(get("/no-such.screen")).andReturn();
    ((CsrfToken) page.getRequest().getAttribute(CsrfToken.class.getName())).getToken();

    assertThat(page.getResponse().getCookie("XSRF-TOKEN")).isNull();
    mvc.perform(post("/no-such.do").with(csrf())).andExpect(cookie().doesNotExist("XSRF-TOKEN"));
  }
}
