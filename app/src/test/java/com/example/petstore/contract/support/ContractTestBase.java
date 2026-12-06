package com.example.petstore.contract.support;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Base class of the HTTP contract tests (design-spec §13): the full application on the {@code test}
 * profile, driven black-box through MockMvc, with {@link FixedTestBeans}.
 *
 * <p>The database and outbox are reset before each test class by {@link FlywayResetExtension},
 * which is registered globally. Subclasses take their beans through the constructor and pass the
 * {@link MockMvc} on: {@code FooContractTest(MockMvc mvc) { super(mvc); }}.
 *
 * <p>Use {@link #get} and {@link #post}: MockMvc does not apply {@code
 * server.servlet.context-path}, so these builders add {@value #CONTEXT_PATH} to both the URI and
 * the request's context path.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(FixedTestBeans.class)
public abstract class ContractTestBase {

  /** design-spec §2, ADR-0027. */
  public static final String CONTEXT_PATH = "/petstore";

  protected final MockMvc mvc;

  protected ContractTestBase(MockMvc mvc) {
    this.mvc = mvc;
  }

  /** A GET of {@code path} (starting with {@code /}) under the context path. */
  protected static MockHttpServletRequestBuilder get(String path, Object... uriVariables) {
    return MockMvcRequestBuilders.get(CONTEXT_PATH + path, uriVariables).contextPath(CONTEXT_PATH);
  }

  /**
   * A POST of {@code path} (starting with {@code /}) under the context path; add the CSRF token.
   */
  protected static MockHttpServletRequestBuilder post(String path, Object... uriVariables) {
    return MockMvcRequestBuilders.post(CONTEXT_PATH + path, uriVariables).contextPath(CONTEXT_PATH);
  }
}
