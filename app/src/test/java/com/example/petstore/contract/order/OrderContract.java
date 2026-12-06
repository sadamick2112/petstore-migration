package com.example.petstore.contract.order;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petstore.contract.support.ContractTestBase;
import com.example.petstore.contract.support.Csrf;
import com.example.petstore.contract.support.OutboxAwait;
import com.example.petstore.contract.support.Pages;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;

/**
 * Browser-like steps for the {@code order} slice and the PurchaseOrder 1.1 reader. The checkout
 * form uses the legacy field names ({@code _a} billing, {@code _b} shipping; design-spec §8). The
 * XML is validated against the legacy DTDs in {@code contract/dtd/} (design-spec §5), with no
 * network access.
 */
abstract class OrderContract extends ContractTestBase {

  /** DEMO VALUE ONLY: the legacy demo password ({@code Populate-UTF8.xml:72-84}). */
  static final String DEMO_PASSWORD = "j2ee";

  /** design-spec §5: the PurchaseOrder 1.1 DOCTYPE public ID. */
  static final String PO_PUBLIC_ID =
      "-//Sun Microsystems, Inc. - J2EE Blueprints Group//DTD PurchaseOrder 1.1//EN";

  final PurchaseOrderOutbox outbox;

  OrderContract(MockMvc mvc, PurchaseOrderOutbox outbox) {
    super(mvc);
    this.outbox = outbox;
  }

  /** Billing: j2ee's account (Populate-UTF8.xml:119-130), state from the §8 list. */
  static Map<String, String> billing() {
    Map<String, String> f = new LinkedHashMap<>();
    f.put("family_name_a", "ABC");
    f.put("given_name_a", "XYZ");
    f.put("address_1_a", "1234 Anywhere Street");
    f.put("address_2_a", "Unit 555");
    f.put("city_a", "Palo Alto");
    f.put("state_or_province_a", "California");
    f.put("postal_code_a", "94303");
    f.put("country_a", "USA");
    f.put("email_a", "aaa@bbb.ccc");
    f.put("telephone_number_a", "555-555-5555");
    return f;
  }

  /** Shipping: test values that differ from billing, so the _a/_b mapping is visible. */
  static Map<String, String> shipping() {
    Map<String, String> f = new LinkedHashMap<>();
    f.put("family_name_b", "Shipfamily");
    f.put("given_name_b", "Bob");
    f.put("address_1_b", "9 Ship Road");
    f.put("address_2_b", "");
    f.put("city_b", "Shipcity");
    f.put("state_or_province_b", "Texas");
    f.put("postal_code_b", "75001");
    f.put("country_b", "Canada");
    f.put("email_b", "ship@example.com");
    f.put("telephone_number_b", "555-111-2222");
    return f;
  }

  static Map<String, String> checkoutForm() {
    Map<String, String> all = new LinkedHashMap<>(billing());
    all.putAll(shipping());
    return all;
  }

  MockHttpSession sessionIn(String locale) throws Exception {
    MockHttpSession session = new MockHttpSession();
    mvc.perform(get("/changelocale.do?locale={locale}", locale).session(session))
        .andExpect(status().isFound());
    return session;
  }

  String page(MockHttpServletRequestBuilder request, ResultMatcher expected) throws Exception {
    return Pages.body(
        mvc.perform(request.accept(MediaType.TEXT_HTML)).andExpect(expected).andReturn());
  }

  String csrf(MockHttpSession session) throws Exception {
    return Csrf.tokenIn(page(get("/signon.screen").session(session), status().isOk()));
  }

  void signOn(MockHttpSession session, String user) throws Exception {
    mvc.perform(
            post("/j_signon_check")
                .session(session)
                .param("j_username", user)
                .param("j_password", DEMO_PASSWORD)
                .param(Csrf.PARAMETER, csrf(session)))
        .andExpect(status().isFound());
  }

  /** Adds an item, then sets its quantity (design-spec §2 cart.do). */
  void add(MockHttpSession session, String itemId, int quantity) throws Exception {
    mvc.perform(
            post("/cart.do")
                .session(session)
                .param("action", "purchase")
                .param("itemId", itemId)
                .param(Csrf.PARAMETER, csrf(session)))
        .andExpect(status().isFound());
    if (quantity != 1) {
      mvc.perform(
              post("/cart.do")
                  .session(session)
                  .param("action", "update")
                  .param("itemQuantity_" + itemId, Integer.toString(quantity))
                  .param(Csrf.PARAMETER, csrf(session)))
          .andExpect(status().isFound());
    }
  }

  /** POST {@code order.do} with the session's token. */
  ResultActions placeOrder(MockHttpSession session, Map<String, String> fields) throws Exception {
    MockHttpServletRequestBuilder request =
        post("/order.do").session(session).param(Csrf.PARAMETER, csrf(session));
    fields.forEach(request::param);
    return mvc.perform(request.accept(MediaType.TEXT_HTML));
  }

  /** The first {@code 1001…} order ID in a page (order_completed.jsp:45-55). */
  static String orderIdIn(String html) {
    Matcher m = Pattern.compile("\\b1001\\d+\\b").matcher(Pages.text(html));
    if (!m.find()) {
      throw new AssertionError("No order ID in page");
    }
    return m.group();
  }

  /**
   * The validated PurchaseOrder of the order shown on a page, read by its order ID. Methods of a
   * class share the outbox and run in random order, so documents are never read by position
   * (contract review B3).
   */
  Document orderDocument(String html) throws Exception {
    return validPurchaseOrder(OutboxAwait.document(outbox, orderIdIn(html)).xml());
  }

  /** The number of documents handed off so far: the baseline for "nothing handed off". */
  int handedOff() {
    return outbox.all().size();
  }

  /** Parses and validates a PurchaseOrder document against the legacy DTDs. */
  static Document validPurchaseOrder(String xml) throws Exception {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setValidating(true);
    factory.setNamespaceAware(false);
    factory.setExpandEntityReferences(false);
    factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
    DocumentBuilder builder = factory.newDocumentBuilder();
    builder.setEntityResolver((publicId, systemId) -> {
      String name = systemId.substring(systemId.lastIndexOf('/') + 1);
      InputStream dtd = OrderContract.class.getResourceAsStream("/contract/dtd/" + name);
      if (dtd == null) {
        throw new AssertionError("Unexpected external entity " + systemId);
      }
      InputSource source = new InputSource(dtd);
      source.setSystemId(systemId);
      return source;
    });
    builder.setErrorHandler(
        new ErrorHandler() {
          @Override
          public void warning(SAXParseException e) {}

          @Override
          public void error(SAXParseException e) throws SAXParseException {
            throw e;
          }

          @Override
          public void fatalError(SAXParseException e) throws SAXParseException {
            throw e;
          }
        });
    return builder.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
  }

  /** The text of the first node an XPath selects, or {@code null} if none. */
  static String text(Document doc, String xpath) throws Exception {
    Node node =
        (Node) XPathFactory.newInstance().newXPath().evaluate(xpath, doc, XPathConstants.NODE);
    return node == null ? null : node.getTextContent();
  }

  static int count(Document doc, String xpath) throws Exception {
    return ((NodeList)
            XPathFactory.newInstance().newXPath().evaluate(xpath, doc, XPathConstants.NODESET))
        .getLength();
  }
}
