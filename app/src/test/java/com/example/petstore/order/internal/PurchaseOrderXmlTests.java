package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.order.OrderCard;
import com.example.petstore.order.OrderContact;
import com.example.petstore.order.OrderLine;
import com.example.petstore.order.OrderPlaced;
import com.example.petstore.shared.Money;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;

/** The PurchaseOrder 1.1 mapping of design-spec §5, FR-63, FR-65, FR-67, FR-68, NFR-19. */
class PurchaseOrderXmlTests {

  private static final OrderCard CARD = new OrderCard("****2334", "Duke Express", "10/2001");

  private static OrderContact contact(String street2, String email, String country) {
    return new OrderContact(
        "Fam & <Co>",
        "Giv",
        "1 \"Main\" St",
        street2,
        "City",
        "Texas",
        "75001",
        country,
        email,
        "555");
  }

  private static OrderPlaced order(
      OrderContact billTo, OrderContact shipTo, Locale locale, List<OrderLine> lines, Money total) {
    return new OrderPlaced(
        "10011",
        "j2ee",
        "bill@example.com",
        LocalDate.of(2026, 1, 15),
        locale,
        billTo,
        shipTo,
        CARD,
        lines,
        total);
  }

  private static OrderPlaced usOrder() {
    return order(
        contact("Unit 5", "bill@example.com", "USA"),
        contact("", "ship@example.com", "Canada"),
        Locale.of("en", "US"),
        List.of(
            new OrderLine("FISH", "FI-SW-01", "EST-1", "0", 2, Money.of("16.50", "USD")),
            new OrderLine("FISH", "FI-FW-01", "EST-4", "1", 1, Money.of("18.50", "USD"))),
        Money.of("51.50", "USD"));
  }

  private static Document parse(String xml) throws Exception {
    // A non-validating read: the DTD checks are in PurchaseOrderXml itself.
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
    return factory
        .newDocumentBuilder()
        .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
  }

  private static String text(Document doc, String xpath) throws Exception {
    return (String)
        XPathFactory.newInstance().newXPath().evaluate(xpath, doc, XPathConstants.STRING);
  }

  private static int count(Document doc, String xpath) throws Exception {
    return ((Number)
            XPathFactory.newInstance().newXPath().evaluate(xpath, doc, XPathConstants.NUMBER))
        .intValue();
  }

  @Test
  void writesTheDoctypeAndTheLocaleAttribute() throws Exception {
    String xml = PurchaseOrderXml.write(usOrder());

    assertThat(xml)
        .contains("<!DOCTYPE PurchaseOrder PUBLIC")
        .contains("-//Sun Microsystems, Inc. - J2EE Blueprints Group//DTD PurchaseOrder 1.1//EN")
        .contains("/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd")
        .contains("encoding=\"UTF-8\"");
    assertThat(text(parse(xml), "/PurchaseOrder/@locale")).isEqualTo("en_US");
  }

  @Test
  void theLocaleAttributeIsLocaleToString() throws Exception {
    OrderPlaced ja =
        order(
            contact("", "a@b.c", "USA"),
            contact("", "", ""),
            Locale.JAPAN,
            usOrder().lines(),
            usOrder().total());

    assertThat(text(parse(PurchaseOrderXml.write(ja)), "/PurchaseOrder/@locale"))
        .isEqualTo("ja_JP");
  }

  @Test
  void amountsArePlainDecimalsAtTheCurrencyScale() throws Exception {
    Document usd = parse(PurchaseOrderXml.write(usOrder()));
    assertThat(text(usd, "/PurchaseOrder/TotalPrice")).isEqualTo("51.50");
    assertThat(text(usd, "/PurchaseOrder/LineItem[1]/UnitPrice")).isEqualTo("16.50");

    OrderPlaced yen =
        order(
            contact("", "a@b.c", "USA"),
            contact("", "", ""),
            Locale.JAPAN,
            List.of(new OrderLine("FISH", "FI-SW-01", "EST-1", "0", 1, Money.of("1951", "JPY"))),
            Money.of("1951", "JPY"));
    Document jpy = parse(PurchaseOrderXml.write(yen));
    assertThat(text(jpy, "/PurchaseOrder/TotalPrice")).isEqualTo("1951");
    assertThat(text(jpy, "/PurchaseOrder/LineItem/UnitPrice")).isEqualTo("1951");
  }

  @Test
  void aVeryLargeAmountIsNotWrittenInScientificNotation() throws Exception {
    Money big = Money.of("123456789012345678.90", "USD");
    OrderPlaced event =
        order(
            contact("", "a@b.c", "USA"),
            contact("", "", ""),
            Locale.US,
            List.of(new OrderLine("FISH", "P", "I", "0", 1, big)),
            big);

    assertThat(text(parse(PurchaseOrderXml.write(event)), "/PurchaseOrder/TotalPrice"))
        .isEqualTo("123456789012345678.90");
  }

  @Test
  void theSecondStreetNameIsWrittenOnlyWhenNotEmpty() throws Exception {
    Document doc = parse(PurchaseOrderXml.write(usOrder()));

    assertThat(count(doc, "count(/PurchaseOrder/BillingInfo//StreetName)")).isEqualTo(2);
    assertThat(text(doc, "/PurchaseOrder/BillingInfo//StreetName[2]")).isEqualTo("Unit 5");
    assertThat(count(doc, "count(/PurchaseOrder/ShippingInfo//StreetName)")).isEqualTo(1);
  }

  @Test
  void aNullStreetTwoWritesOnlyOneStreetName() throws Exception {
    OrderPlaced event =
        order(
            contact(null, "a@b.c", "USA"),
            contact(null, "", ""),
            Locale.US,
            usOrder().lines(),
            usOrder().total());

    assertThat(count(parse(PurchaseOrderXml.write(event)), "count(//StreetName)")).isEqualTo(2);
  }

  @Test
  void aNullBecomesAnEmptyElement() throws Exception {
    OrderPlaced event =
        order(
            contact("", null, null),
            contact("", null, null),
            Locale.US,
            usOrder().lines(),
            usOrder().total());

    Document doc = parse(PurchaseOrderXml.write(event));

    assertThat(count(doc, "count(/PurchaseOrder/BillingInfo/ContactInfo/Email)")).isEqualTo(1);
    assertThat(text(doc, "/PurchaseOrder/BillingInfo/ContactInfo/Email")).isEmpty();
    assertThat(text(doc, "/PurchaseOrder/BillingInfo/ContactInfo/Address/Country")).isEmpty();
  }

  @Test
  void billingAndShippingComeFromTheirOwnContacts() throws Exception {
    Document doc = parse(PurchaseOrderXml.write(usOrder()));

    assertThat(text(doc, "/PurchaseOrder/BillingInfo//Email")).isEqualTo("bill@example.com");
    assertThat(text(doc, "/PurchaseOrder/ShippingInfo//Email")).isEqualTo("ship@example.com");
    assertThat(text(doc, "/PurchaseOrder/ShippingInfo//Country")).isEqualTo("Canada");
    assertThat(text(doc, "/PurchaseOrder/EmailId")).isEqualTo("bill@example.com");
  }

  @Test
  void orderDateAndTheMaskedCardAreWritten() throws Exception {
    Document doc = parse(PurchaseOrderXml.write(usOrder()));

    assertThat(text(doc, "/PurchaseOrder/OrderDate")).isEqualTo("2026-01-15");
    assertThat(text(doc, "/PurchaseOrder/CreditCard/CardNumber")).isEqualTo("****2334");
    assertThat(text(doc, "/PurchaseOrder/CreditCard/CardType")).isEqualTo("Duke Express");
    assertThat(text(doc, "/PurchaseOrder/CreditCard/ExpiryDate")).isEqualTo("10/2001");
  }

  @Test
  void specialCharactersAndNonLatinTextAreEscapedAndKept() throws Exception {
    OrderContact ja =
        new OrderContact("富士", "政憲", "歌舞伎町1-3-5", "", "東京都", "Texas", "1", "USA", "", "1");
    OrderPlaced event =
        order(ja, contact("", "", ""), Locale.JAPAN, usOrder().lines(), usOrder().total());

    String xml = PurchaseOrderXml.write(event);

    assertThat(text(parse(xml), "/PurchaseOrder/BillingInfo//FamilyName")).isEqualTo("富士");
    assertThat(text(parse(xml), "/PurchaseOrder/ShippingInfo//FamilyName")).isEqualTo("Fam & <Co>");
    assertThat(xml).contains("Fam &amp; &lt;Co&gt;");
  }

  @Test
  void lineItemsKeepTheirOrderAndNumbers() throws Exception {
    Document doc = parse(PurchaseOrderXml.write(usOrder()));

    assertThat(text(doc, "/PurchaseOrder/LineItem[1]/ItemId")).isEqualTo("EST-1");
    assertThat(text(doc, "/PurchaseOrder/LineItem[1]/LineNum")).isEqualTo("0");
    assertThat(text(doc, "/PurchaseOrder/LineItem[1]/Quantity")).isEqualTo("2");
    assertThat(text(doc, "/PurchaseOrder/LineItem[2]/LineNum")).isEqualTo("1");
  }

  @Test
  void anOrderWithNoLinesBreaksTheDtdAndIsRejected() {
    OrderPlaced empty =
        order(contact("", "", ""), contact("", "", ""), Locale.US, List.of(), Money.of("0", "USD"));

    assertThatThrownBy(() -> PurchaseOrderXml.write(empty))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageNotContaining("Fam");
  }

  // NFR-19: external entities and external DTDs are never loaded.

  @Test
  void validateAcceptsTheWriterOutput() {
    PurchaseOrderXml.validate(PurchaseOrderXml.write(usOrder()));
  }

  @Test
  void validateRejectsAnExternalEntityAndNeverReadsTheFile(@TempDir Path dir) throws IOException {
    Path secret = dir.resolve("secret.txt");
    Files.writeString(secret, "TOP-SECRET-MARKER");
    String xml =
        PurchaseOrderXml.write(usOrder())
            .replace(
                "/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd\"",
                "/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd\" [<!ENTITY"
                    + " xxe SYSTEM \""
                    + secret.toUri()
                    + "\">]")
            .replace("<OrderId>10011", "<OrderId>&xxe;");

    assertThatThrownBy(() -> PurchaseOrderXml.validate(xml))
        .isInstanceOf(IllegalStateException.class)
        .satisfies(e -> assertThat(String.valueOf(e.getMessage())).doesNotContain("TOP-SECRET"));
  }

  @Test
  void validateRejectsADoctypeThatPointsAtAnotherDtd() {
    String xml =
        PurchaseOrderXml.write(usOrder())
            .replace(
                "/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd",
                "http://127.0.0.1:9/evil.dtd");

    assertThatThrownBy(() -> PurchaseOrderXml.validate(xml))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void validateRejectsADocumentThatBreaksTheDtd() {
    String xml = PurchaseOrderXml.write(usOrder()).replace("<UserId>j2ee</UserId>", "");

    assertThatThrownBy(() -> PurchaseOrderXml.validate(xml))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void charactersIllegalInXmlAreDroppedSoTheDocumentStaysValid() throws Exception {
    OrderContact dirty =
        new OrderContact(
            "Fa\u0000m\u0008",
            "Gi\u001Fv",
            "1 \uFFFE St",
            "",
            "Ci\uD800ty",
            "Texas",
            "1",
            "USA",
            "a@b.c",
            "5\u000B5");
    OrderPlaced event = order(dirty, dirty, Locale.US, usOrder().lines(), usOrder().total());

    String xml = PurchaseOrderXml.write(event);

    Document doc = parse(xml);
    assertThat(text(doc, "/PurchaseOrder/BillingInfo//FamilyName")).isEqualTo("Fam");
    assertThat(text(doc, "/PurchaseOrder/BillingInfo//GivenName")).isEqualTo("Giv");
    assertThat(text(doc, "/PurchaseOrder/BillingInfo//StreetName")).isEqualTo("1  St");
    assertThat(text(doc, "/PurchaseOrder/BillingInfo//City")).isEqualTo("City");
    assertThat(text(doc, "/PurchaseOrder/BillingInfo//Phone")).isEqualTo("55");
  }

  @Test
  void tabsNewlinesAndSupplementaryCharactersAreKept() throws Exception {
    OrderContact c =
        new OrderContact(
            "A\tB", "G", "1 St", "", "C", "Texas", "1", "USA", "a@b.c", "\uD83D\uDC1F");
    OrderPlaced event = order(c, c, Locale.US, usOrder().lines(), usOrder().total());

    Document doc = parse(PurchaseOrderXml.write(event));

    assertThat(text(doc, "/PurchaseOrder/BillingInfo//FamilyName")).isEqualTo("A\tB");
    assertThat(text(doc, "/PurchaseOrder/BillingInfo//Phone")).isEqualTo("\uD83D\uDC1F");
  }
}
