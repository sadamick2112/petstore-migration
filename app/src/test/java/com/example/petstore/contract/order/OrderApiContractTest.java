package com.example.petstore.contract.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.FixedTestBeans;
import com.example.petstore.contract.support.OutboxAwait;
import com.example.petstore.order.PurchaseOrderOutbox;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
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
 * FR-75 [orders]: {@code POST /api/v1/orders} (design-spec §4: {@code {billTo, shipTo}} → 201
 * {@code {orderId, email}}; 400, 401, 409 empty cart) uses the session sign-on and cart, {@code
 * X-CSRF-TOKEN}, and JSON errors with a correlation ID. Legacy had no API ({@code
 * P/docroot/WEB-INF/web.xml:91-158}); deviation (ADR-0004). Billing values: j2ee's account ({@code
 * Populate-UTF8.xml:119-130}).
 */
@Tag("order")
@Tag("deviation")
class OrderApiContractTest extends OrderContract {

  private static final String CONTACT =
      """
      {"familyName": "%s", "givenName": "XYZ", "street1": "1234 Anywhere Street",
       "street2": "Unit 555", "city": "Palo Alto", "state": "California", "zip": "94303",
       "country": "USA", "phone": "555-555-5555", "email": "aaa@bbb.ccc"}
      """;

  private static final String ORDER =
      "{\"billTo\": "
          + CONTACT.formatted("ABC")
          + ", \"shipTo\": "
          + CONTACT.formatted("ABC")
          + "}";

  OrderApiContractTest(MockMvc mvc, PurchaseOrderOutbox outbox) {
    super(mvc, outbox);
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

  private MockHttpServletRequestBuilder postOrder(
      MockHttpSession session, String body, boolean csrf) throws Exception {
    MockHttpServletRequestBuilder request =
        post("/api/v1/orders")
            .session(session)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body);
    if (csrf) {
      String token = json(get("/api/v1/csrf").session(session), status().isOk()).read("$.token");
      request.header(Csrf.HEADER, token);
    }
    return request;
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] an anonymous order call is a JSON 401")
  void anonymousIs401() throws Exception {
    MockHttpSession session = new MockHttpSession();
    int before = handedOff();

    DocumentContext error = json(postOrder(session, ORDER, true), status().isUnauthorized());

    assertThat(error.read("$.status", Integer.class)).isEqualTo(401);
    assertThat(error.read("$.correlationId", String.class))
        .isEqualTo(FixedTestBeans.CORRELATION_ID);
    OutboxAwait.staysAt(outbox, before, Duration.ofMillis(300));
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] a signed-on order is 201 with orderId and email, and handed off")
  void placesAnOrder() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");
    add(session, "EST-1", 1);

    DocumentContext created = json(postOrder(session, ORDER, true), status().isCreated());

    String orderId = created.read("$.orderId");
    assertThat(orderId).startsWith("1001");
    assertThat(created.read("$.email", String.class)).isEqualTo("aaa@bbb.ccc");
    // The handed-off order is this user's (UserId = the signed-on user,
    // PurchaseOrder.java:256-276).
    assertThat(
            text(
                validPurchaseOrder(OutboxAwait.document(outbox, orderId).xml()),
                "/PurchaseOrder/UserId"))
        .isEqualTo("j2ee");
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] an empty cart is a JSON 409")
  void emptyCartIs409() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");

    DocumentContext error = json(postOrder(session, ORDER, true), status().isConflict());

    assertThat(error.read("$.status", Integer.class)).isEqualTo(409);
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] a missing required field is a 400 with fields")
  void invalidIs400() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");
    add(session, "EST-1", 1);
    String invalid =
        "{\"billTo\": " + CONTACT.formatted("") + ", \"shipTo\": " + CONTACT.formatted("ABC") + "}";
    int before = handedOff();

    DocumentContext error = json(postOrder(session, invalid, true), status().isBadRequest());

    Map<String, Object> fields = error.read("$.fields");
    assertThat(fields).isNotEmpty();
    OutboxAwait.staysAt(outbox, before, Duration.ofMillis(300));
  }

  @Test
  @DisplayName("[FR-75][ADR-0004] an order without X-CSRF-TOKEN gets 403")
  void withoutCsrfIs403() throws Exception {
    MockHttpSession session = sessionIn("en_US");
    signOn(session, "j2ee");
    add(session, "EST-1", 1);
    int before = handedOff();

    json(postOrder(session, ORDER, false), status().isForbidden());

    OutboxAwait.staysAt(outbox, before, Duration.ofMillis(300));
  }
}
