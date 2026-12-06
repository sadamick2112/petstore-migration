package com.example.petstore.signon.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * The {@code prod} profile hardening (NFR-14, ADR-0014). The values are test values, not secrets.
 */
@SpringBootTest(
    properties = {
      "PETSTORE_CARD_KEY=QUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUE=",
      "PETSTORE_DB_URL=jdbc:h2:mem:petstore-signon-prod-check"
    })
@AutoConfigureMockMvc
@ActiveProfiles("prod")
class ProdHardeningIntegrationTests {

  private final MockMvc mvc;
  private final BpSignonCookie bpSignonCookie;
  private final Environment env;

  ProdHardeningIntegrationTests(MockMvc mvc, BpSignonCookie bpSignonCookie, Environment env) {
    this.mvc = mvc;
    this.bpSignonCookie = bpSignonCookie;
    this.env = env;
  }

  @Test
  void bpSignonCookieIsSecureInProd() {
    assertThat(bpSignonCookie.remember("shopper").toString()).contains("Secure");
    assertThat(bpSignonCookie.forget().toString()).contains("Secure");
  }

  @Test
  void theSessionCookieIsSecureInProd() {
    assertThat(env.getProperty("server.servlet.session.cookie.secure", Boolean.class)).isTrue();
  }

  @Test
  void strictTransportSecurityIsSentOnSecureRequests() throws Exception {
    mvc.perform(get("/petstore/signon.screen").contextPath("/petstore").secure(true))
        .andExpect(header().exists("Strict-Transport-Security"));
  }

  @Test
  void noDemoUsersExistAndNoDemoValuesAreRenderedInProd() throws Exception {
    MvcResult page =
        mvc.perform(get("/petstore/signon.screen").contextPath("/petstore").secure(true))
            .andReturn();

    String html = page.getResponse().getContentAsString();
    assertThat(html).contains("name=\"j_username\"");
    assertThat(html).doesNotContain("value=\"j2ee\"");
  }
}
