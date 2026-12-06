package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.shared.CorrelationIdSupplier;
import com.example.petstore.shared.NotFoundException;
import com.example.petstore.testsupport.CatalogSliceStubs;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.context.MessageSourceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.stereotype.Controller;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * The global HTML and REST handlers, the correlation ID, the layout and UTF-8 (design-spec §3, §7,
 * §10; NFR-15, NFR-16). Real Thymeleaf templates and the real message bundles are used.
 */
@WebMvcTest(
    controllers = {
      SharedWebTests.HtmlProbe.class,
      SharedWebTests.RestProbe.class,
      LandingController.class,
      ChangeLocaleController.class
    })
@ImportAutoConfiguration(MessageSourceAutoConfiguration.class)
@Import({
  SharedWebConfig.class,
  SharedWebTests.TestSecurity.class,
  SharedWebTests.Fixed.class,
  CatalogSliceStubs.class,
  SharedWebTests.HtmlProbe.class,
  SharedWebTests.RestProbe.class,
  SharedWebTests.ModuleAdvice.class
})
class SharedWebTests {

  private static final String CTX = "/petstore";
  private static final String SECRET = "secret-detail-4711";

  /** A module's own exception, mapped by a module advice that runs before the shared one. */
  static class ModuleException extends NotFoundException {
    private static final long serialVersionUID = 1L;

    ModuleException() {
      super(SECRET);
    }
  }

  @Controller
  static class HtmlProbe {
    @GetMapping("/probe/missing.screen")
    String missing() {
      throw new NotFoundException(SECRET);
    }

    @GetMapping("/probe/specific.screen")
    String specific() {
      throw new ModuleException();
    }

    @GetMapping("/probe/boom.screen")
    String boom() {
      throw new IllegalStateException(SECRET);
    }

    @GetMapping("/probe/param.screen")
    String param(@org.springframework.web.bind.annotation.RequestParam int n) {
      return "shared/not_found";
    }

    @GetMapping("/probe/layout.screen")
    String layout() {
      return "shared/not_found";
    }
  }

  @RestController
  static class RestProbe {
    record Body(@NotBlank(message = "{contact.familyName.required}") String familyName) {}

    @GetMapping("/api/v1/probe/missing")
    String missing() {
      throw new NotFoundException(SECRET);
    }

    @GetMapping("/api/v1/probe/param")
    String param(@org.springframework.web.bind.annotation.RequestParam int n) {
      return "x";
    }

    @GetMapping("/api/v1/probe/boom")
    String boom() {
      throw new IllegalStateException(SECRET);
    }

    @PostMapping("/api/v1/probe/validate")
    String validate(@Valid @RequestBody Body body) {
      return body.familyName();
    }
  }

  @ControllerAdvice
  @Order(Ordered.HIGHEST_PRECEDENCE)
  static class ModuleAdvice {
    @ExceptionHandler(ModuleException.class)
    @ResponseBody
    String handle() {
      return "module-handled";
    }
  }

  /** Permit-all with CSRF, as the scaffold's chain (design-spec §9), local to this slice test. */
  @TestConfiguration(proxyBeanMethods = false)
  static class TestSecurity {
    @Bean
    org.springframework.security.web.SecurityFilterChain chain(
        org.springframework.security.config.annotation.web.builders.HttpSecurity http)
        throws Exception {
      return http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll()).build();
    }
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class Fixed {
    @Bean
    @org.springframework.context.annotation.Primary
    CorrelationIdSupplier fixedCorrelationIds() {
      return () -> "test-correlation-id";
    }
  }

  private final MockMvc mvc;

  SharedWebTests(MockMvc mvc) {
    this.mvc = mvc;
  }

  private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder html(
      String path) {
    return get(CTX + path).contextPath(CTX).accept(MediaType.TEXT_HTML);
  }

  private String body(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder r)
      throws Exception {
    return new String(
        mvc.perform(r).andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
  }

  // ---- HTML errors ----

  @Test
  void notFoundExceptionRendersTheLocalized404WithoutItsMessage() throws Exception {
    mvc.perform(html("/probe/missing.screen"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
        .andExpect(content().encoding(StandardCharsets.UTF_8))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Page Not Found")))
        .andExpect(
            content()
                .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(SECRET))))
        .andExpect(
            content()
                .string(
                    org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("/probe/missing"))));
  }

  @Test
  void anUnknownPathRendersThe404() throws Exception {
    mvc.perform(html("/zq_unknown.screen"))
        .andExpect(status().isNotFound())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Page Not Found")))
        .andExpect(
            content()
                .string(
                    org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("zq_unknown"))));
  }

  @Test
  void aPostWithTheTokenToAnUnknownPathRenders404() throws Exception {
    mvc.perform(post(CTX + "/zq_unknown.do").contextPath(CTX).with(csrf()))
        .andExpect(status().isNotFound());
  }

  @Test
  void aWrongMethodIsA405WithAnAllowHeader() throws Exception {
    mvc.perform(post(CTX + "/probe/missing.screen").contextPath(CTX).with(csrf()))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(header().string("Allow", org.hamcrest.Matchers.containsString("GET")));
  }

  @Test
  void anyOtherExceptionRendersGeneralErrorWithTheCorrelationIdOnly() throws Exception {
    String html = body(html("/probe/boom.screen"));

    mvc.perform(html("/probe/boom.screen")).andExpect(status().isInternalServerError());
    assertThat(html)
        .contains("Server Error")
        .contains("Reference: test-correlation-id")
        .doesNotContain(SECRET)
        .doesNotContain("IllegalStateException")
        .doesNotContain("java.lang.")
        .doesNotContain("at com.example");
  }

  @Test
  void aModuleAdviceWithHigherPrecedenceWinsOverTheSharedOne() throws Exception {
    mvc.perform(html("/probe/specific.screen"))
        .andExpect(status().isOk())
        .andExpect(content().string("module-handled"));
  }

  @Test
  void theMostSpecificHandlerWithinTheSharedAdviceWins() throws Exception {
    // NotFoundException must not fall through to the catch-all Exception handler (NFR-16).
    mvc.perform(html("/probe/missing.screen")).andExpect(status().isNotFound());
    mvc.perform(html("/probe/boom.screen")).andExpect(status().isInternalServerError());
  }

  // ---- REST errors ----

  @Test
  void restNotFoundIsJson404() throws Exception {
    mvc.perform(get(CTX + "/api/v1/probe/missing").contextPath(CTX))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.error").value("Not Found"))
        .andExpect(jsonPath("$.correlationId").value("test-correlation-id"))
        .andExpect(jsonPath("$.fields").doesNotExist())
        .andExpect(
            content()
                .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(SECRET))));
  }

  @Test
  void restUnknownPathIsJson404() throws Exception {
    mvc.perform(get(CTX + "/api/v1/zq_nothing").contextPath(CTX))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.correlationId").value("test-correlation-id"));
  }

  @Test
  void restWrongMethodIsJson405() throws Exception {
    mvc.perform(post(CTX + "/api/v1/probe/missing").contextPath(CTX).with(csrf()))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(jsonPath("$.status").value(405));
  }

  @Test
  void restOtherExceptionIsJson500WithoutDetail() throws Exception {
    mvc.perform(get(CTX + "/api/v1/probe/boom").contextPath(CTX))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.status").value(500))
        .andExpect(jsonPath("$.error").value("Internal Server Error"))
        .andExpect(
            content()
                .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(SECRET))));
  }

  @Test
  void restValidationFailureIs400WithFieldKeys() throws Exception {
    mvc.perform(
            post(CTX + "/api/v1/probe/validate")
                .contextPath(CTX)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"familyName\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.fields.familyName").value("contact.familyName.required"));
  }

  @Test
  void restUnreadableBodyIsJson400() throws Exception {
    mvc.perform(
            post(CTX + "/api/v1/probe/validate")
                .contextPath(CTX)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{not json"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.fields").doesNotExist());
  }

  // ---- framework client errors (owner decision: their own 4xx, not the 500 catch-all) ----

  @Test
  void htmlMissingParameterIs400WithoutAGeneralErrorPage() throws Exception {
    mvc.perform(html("/probe/param.screen"))
        .andExpect(status().isBadRequest())
        .andExpect(content().string(""));
  }

  @Test
  void htmlTypeMismatchIs400() throws Exception {
    mvc.perform(html("/probe/param.screen").param("n", "abc")).andExpect(status().isBadRequest());
  }

  @Test
  void restMissingParameterAndTypeMismatchAreJson400() throws Exception {
    for (var request :
        new org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder[] {
          get(CTX + "/api/v1/probe/param").contextPath(CTX),
          get(CTX + "/api/v1/probe/param").contextPath(CTX).param("n", "abc")
        }) {
      mvc.perform(request)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.status").value(400))
          .andExpect(jsonPath("$.error").value("Bad Request"))
          .andExpect(jsonPath("$.correlationId").value("test-correlation-id"))
          .andExpect(
              content()
                  .string(
                      org.hamcrest.Matchers.not(
                          org.hamcrest.Matchers.containsString("n" + "\":\"abc"))));
    }
  }

  @Test
  void restUnsupportedMediaTypeIsJson415() throws Exception {
    mvc.perform(
            post(CTX + "/api/v1/probe/validate")
                .contextPath(CTX)
                .with(csrf())
                .contentType(MediaType.TEXT_PLAIN)
                .content("x"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.status").value(415));
  }

  // ---- layout ----

  @Test
  void anonymousUsersSeeSignInAndTheBannerLinks() throws Exception {
    String html = body(html("/probe/layout.screen"));

    assertThat(html)
        .contains("Sign in")
        .doesNotContain("Sign out")
        .contains("href=\"/petstore/signon_welcome.screen\"")
        .contains("href=\"/petstore/customer.do\"")
        .contains("href=\"/petstore/cart.do\"")
        .contains("action=\"/petstore/search.screen\"")
        .contains("name=\"keywords\"")
        .contains("href=\"/petstore/changelocale.do?locale=en_US\"")
        .contains("href=\"/petstore/changelocale.do?locale=ja_JP\"")
        .contains("href=\"/petstore/changelocale.do?locale=zh_CN\"")
        .contains("Pets");
  }

  @Test
  @WithMockUser("j2ee")
  void signedOnUsersSeeASignOutForm() throws Exception {
    String html = body(html("/probe/layout.screen"));

    assertThat(html)
        .contains("Sign out")
        .doesNotContain("signon_welcome.screen")
        .contains("action=\"/petstore/signoff.do\"")
        .contains("name=\"_csrf\"");
  }

  @Test
  void theLayoutShowsTheSessionLocale() throws Exception {
    var session = new org.springframework.mock.web.MockHttpSession();
    mvc.perform(get(CTX + "/changelocale.do?locale=ja_JP").contextPath(CTX).session(session))
        .andExpect(status().isFound());

    String html = body(html("/probe/layout.screen").session(session));

    assertThat(html).contains("カート").contains("検索");
  }

  @Test
  void theLocaleParameterOverridesOneRequestOnly() throws Exception {
    var session = new org.springframework.mock.web.MockHttpSession();

    assertThat(body(html("/probe/layout.screen").param("locale", "ja_JP").session(session)))
        .contains("カート");
    assertThat(body(html("/probe/layout.screen").session(session)))
        .contains("Cart")
        .doesNotContain("カート");
  }

  // ---- landing and locale change ----

  @Test
  void rootAndIndexJspRedirectToMain() throws Exception {
    for (String path : new String[] {"/", "/index.jsp"}) {
      mvc.perform(get(CTX + path).contextPath(CTX))
          .andExpect(status().isFound())
          .andExpect(header().string("Location", CTX + "/main.screen"));
    }
  }

  @Test
  void changeLocaleRedirectsToTheReferrer() throws Exception {
    mvc.perform(
            get(CTX + "/changelocale.do")
                .contextPath(CTX)
                .param("locale", "zh_CN")
                .header("Referer", "http://localhost/petstore/category.screen?category_id=FISH"))
        .andExpect(status().isFound())
        .andExpect(header().string("Location", CTX + "/category.screen?category_id=FISH"));
  }

  @Test
  void changeLocaleWithoutAParameterResetsToTheDefault() throws Exception {
    var session = new org.springframework.mock.web.MockHttpSession();
    mvc.perform(get(CTX + "/changelocale.do?locale=ja_JP").contextPath(CTX).session(session));
    mvc.perform(get(CTX + "/changelocale.do").contextPath(CTX).session(session))
        .andExpect(status().isFound());

    assertThat(body(html("/probe/layout.screen").session(session))).contains("Cart");
  }

  @Test
  void changeLocaleIsGetOnly() throws Exception {
    mvc.perform(post(CTX + "/changelocale.do").contextPath(CTX).with(csrf()))
        .andExpect(status().isMethodNotAllowed());
  }
}
