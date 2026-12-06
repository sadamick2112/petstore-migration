package com.example.petstore.contract.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.FixedTestBeans;
import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.signon.UserRegistration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * FR-41: an infrastructure failure during sign-up shows {@code general_error.screen}, not {@code
 * duplicate_account.screen}.
 *
 * <p>Legacy: {@code CreateUserEJBAction.java:84-101} turned every create failure into a duplicate
 * account (AUD-38). Deviation (ADR-0009). Failure seam (design-spec §13): {@code
 * UserRegistration.register} throws {@code DataAccessResourceFailureException} during {@code
 * createcustomer.do}. Texts: {@code contract/text/en_US.tsv} ({@code general_error.jsp:62}, {@code
 * duplicate_account.jsp:44}).
 */
@Tag("customer")
@Tag("deviation")
@MockitoSpyBean(types = UserRegistration.class)
class SignUpFailureContractTest extends CustomerContract {

  private final UserRegistration registration;

  SignUpFailureContractTest(MockMvc mvc, UserRegistration registration) {
    super(mvc);
    this.registration = registration;
  }

  @Test
  @DisplayName("[FR-41][ADR-0009] a database failure at sign-up shows the general error page")
  void infrastructureFailureShowsGeneralError() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    createUser(session, "failing1", NEW_PASSWORD, NEW_PASSWORD).andExpect(status().isOk());
    doThrow(new DataAccessResourceFailureException("db down"))
        .when(registration)
        .register(any(), any());

    String html =
        Pages.body(
            createCustomer(session, newAccount())
                .andExpect(status().isInternalServerError())
                .andReturn());

    assertThat(Pages.text(html))
        .contains(LegacyText.get("en_US", "general_error.heading"))
        .contains(FixedTestBeans.CORRELATION_ID)
        .doesNotContain(LegacyText.get("en_US", "duplicate_account.heading"));
    assertThat(html).doesNotContain("db down");
  }
}
