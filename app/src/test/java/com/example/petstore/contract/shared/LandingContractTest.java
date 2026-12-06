package com.example.petstore.contract.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.ContractTestBase;
import java.net.URI;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-71: {@code /petstore/} and {@code /petstore/index.jsp} redirect to {@code main.screen}.
 *
 * <p>Legacy: the welcome file is {@code index.jsp} ({@code P/docroot/WEB-INF/web.xml:165-167}), a
 * landing page with Populate and enter links ({@code P/docroot/index.jsp:77-85}). Deviation
 * (ADR-0027): context path {@code /petstore}, and both URLs answer 302 to {@code main.screen}.
 */
@Tag("shared")
@Tag("deviation")
class LandingContractTest extends ContractTestBase {

  LandingContractTest(MockMvc mvc) {
    super(mvc);
  }

  private URI redirectOf(String path) throws Exception {
    String location =
        mvc.perform(get(path))
            .andExpect(status().isFound())
            .andReturn()
            .getResponse()
            .getHeader(HttpHeaders.LOCATION);
    assertThat(location).isNotNull();
    return URI.create(location);
  }

  @Test
  @DisplayName("[FR-71][ADR-0027] /petstore/ redirects to main.screen")
  void rootRedirectsToMain() throws Exception {
    // web.xml:165-167 (welcome file); ADR-0027 Decision: 302 to main.screen.
    URI target = redirectOf("/");

    assertThat(target.getPath()).isEqualTo("/petstore/main.screen");
    assertThat(target.getRawQuery()).isNull();
  }

  @Test
  @DisplayName("[FR-71][ADR-0027] /petstore/index.jsp redirects to main.screen")
  void indexJspRedirectsToMain() throws Exception {
    // index.jsp:77-85 (legacy landing page); ADR-0027 Decision: 302 to main.screen.
    URI target = redirectOf("/index.jsp");

    assertThat(target.getPath()).isEqualTo("/petstore/main.screen");
    assertThat(target.getRawQuery()).isNull();
  }
}
