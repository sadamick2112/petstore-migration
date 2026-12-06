package com.example.petstore.contract.signon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.Csrf;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-75 [csrf]: the API takes the CSRF token in {@code X-CSRF-TOKEN}, served by {@code GET
 * /api/v1/csrf} as {@code {headerName, token}} (design-spec §4, §9; ADR-0004, ADR-0011). Legacy had
 * no API ({@code P/docroot/WEB-INF/web.xml:91-158}).
 */
@Tag("signon")
@Tag("deviation")
class CsrfApiContractTest extends SignonContract {

  CsrfApiContractTest(MockMvc mvc) {
    super(mvc);
  }

  private DocumentContext csrfEndpoint(MockHttpSession session) throws Exception {
    return JsonPath.parse(
        mvc.perform(get("/api/v1/csrf").session(session).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8));
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] GET /api/v1/csrf names the header and gives a token")
  void csrfEndpoint() throws Exception {
    DocumentContext csrf = csrfEndpoint(new MockHttpSession());

    assertThat(csrf.read("$.headerName", String.class)).isEqualTo(Csrf.HEADER);
    assertThat(csrf.read("$.token", String.class)).isNotBlank();
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] a POST with the token in X-CSRF-TOKEN is accepted")
  void tokenInHeaderIsAccepted() throws Exception {
    MockHttpSession session = new MockHttpSession();
    String token = csrfEndpoint(session).read("$.token", String.class);

    mvc.perform(
            post("/api/v1/cart/items")
                .session(session)
                .header(Csrf.HEADER, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"itemId\":\"EST-1\"}")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] a token from another session is refused with 403")
  void tokenFromAnotherSessionIsRefused() throws Exception {
    String foreign = csrfEndpoint(new MockHttpSession()).read("$.token", String.class);
    MockHttpSession session = new MockHttpSession();
    csrfEndpoint(session);

    mvc.perform(
            post("/api/v1/cart/items")
                .session(session)
                .header(Csrf.HEADER, foreign)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"itemId\":\"EST-1\"}")
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isForbidden());
  }
}
