package com.example.petstore.order.internal;

import com.example.petstore.order.OrderCard;
import com.example.petstore.order.OrderContact;
import com.example.petstore.order.OrderLine;
import com.example.petstore.order.OrderPlaced;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringWriter;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * Writes the PurchaseOrder 1.1 document of an {@link OrderPlaced} (design-spec §5, ADR-0007) and
 * checks it against the legacy DTDs. Element order follows {@code PurchaseOrder.dtd}. The writer
 * only builds and serializes a DOM; the check parses with external entities off and resolves the
 * DTDs from the classpath only (NFR-19, AUD-74), so nothing is read from the file system or the
 * network. Messages and stack traces never carry the document (NFR-13).
 */
final class PurchaseOrderXml {

  static final String PUBLIC_ID =
      "-//Sun Microsystems, Inc. - J2EE Blueprints Group//DTD PurchaseOrder 1.1//EN";
  static final String SYSTEM_ID =
      "/com/sun/j2ee/blueprints/purchaseorder/rsrc/schemas/PurchaseOrder.dtd";

  /** The only external entities the check will open: legacy system ID to classpath resource. */
  private static final Map<String, String> DTDS =
      Map.of(
          SYSTEM_ID,
          "/dtd/PurchaseOrder.dtd",
          "/com/sun/j2ee/blueprints/contactinfo/rsrc/schemas/ContactInfo.dtd",
          "/dtd/ContactInfo.dtd",
          "/com/sun/j2ee/blueprints/address/rsrc/schemas/Address.dtd",
          "/dtd/Address.dtd",
          "/com/sun/j2ee/blueprints/creditcard/rsrc/schemas/CreditCard.dtd",
          "/dtd/CreditCard.dtd",
          "/com/sun/j2ee/blueprints/lineitem/rsrc/schemas/LineItem.dtd",
          "/dtd/LineItem.dtd");

  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

  private PurchaseOrderXml() {}

  /**
   * Builds, serializes (UTF-8, with the DOCTYPE) and checks the document.
   *
   * @throws IllegalStateException if the document cannot be built or does not satisfy the DTD
   */
  static String write(OrderPlaced event) {
    String xml = serialize(build(event));
    validate(xml);
    return xml;
  }

  /**
   * Parses the document with the DTD.
   *
   * @throws IllegalStateException if it is not valid, declares its own entities, or asks for any
   *     other external resource
   */
  static void validate(String xml) {
    try {
      DocumentBuilder builder = hardenedFactory().newDocumentBuilder();
      builder.setEntityResolver((publicId, systemId) -> classpathDtd(systemId));
      builder.setErrorHandler(new Strict());
      Document parsed =
          builder.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
      if (parsed.getDoctype() == null || parsed.getDoctype().getInternalSubset() != null) {
        throw new IllegalStateException("PurchaseOrder XML must not declare its own DTD content");
      }
    } catch (SAXParseException e) {
      throw new IllegalStateException(
          "PurchaseOrder XML failed its DTD check at line "
              + e.getLineNumber()
              + ", column "
              + e.getColumnNumber(),
          e);
    } catch (SAXException | IOException | ParserConfigurationException e) {
      throw new IllegalStateException("PurchaseOrder XML could not be checked", e);
    }
  }

  private static DocumentBuilderFactory hardenedFactory() throws ParserConfigurationException {
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setValidating(true);
    factory.setNamespaceAware(false);
    factory.setXIncludeAware(false);
    factory.setExpandEntityReferences(false);
    factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    // Parameter entities stay on: the legacy DTD itself is made of external parameter entities,
    // which the resolver above serves from the classpath and nothing else.
    factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
    return factory;
  }

  private static InputSource classpathDtd(String systemId) throws SAXException {
    String resource = null;
    try {
      URI uri = new URI(systemId);
      boolean local = uri.getScheme() == null || "file".equals(uri.getScheme());
      resource = local ? DTDS.get(uri.getPath()) : null;
    } catch (URISyntaxException | NullPointerException e) {
      // fall through: not a known DTD
    }
    InputStream stream =
        resource == null ? null : PurchaseOrderXml.class.getResourceAsStream(resource);
    if (stream == null) {
      throw new SAXException("External entity not allowed");
    }
    InputSource source = new InputSource(stream);
    source.setSystemId(systemId);
    return source;
  }

  private static Document build(OrderPlaced e) {
    try {
      Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
      Element root = doc.createElement("PurchaseOrder");
      // Written explicitly: the DTD default (en_US) would hide a missing attribute.
      root.setAttribute("locale", e.locale().toString());
      doc.appendChild(root);
      text(root, "OrderId", e.orderId());
      text(root, "UserId", e.userId());
      text(root, "EmailId", e.email());
      text(root, "OrderDate", e.orderDate().format(DATE));
      contact(append(root, "ShippingInfo"), e.shipTo());
      contact(append(root, "BillingInfo"), e.billTo());
      text(root, "TotalPrice", e.total().amount().toPlainString());
      card(append(root, "CreditCard"), e.card());
      for (OrderLine line : e.lines()) {
        line(append(root, "LineItem"), line);
      }
      return doc;
    } catch (ParserConfigurationException ex) {
      throw new IllegalStateException("PurchaseOrder XML could not be built", ex);
    }
  }

  private static void contact(Element parent, OrderContact c) {
    Element info = append(parent, "ContactInfo");
    text(info, "FamilyName", c.familyName());
    text(info, "GivenName", c.givenName());
    Element address = append(info, "Address");
    text(address, "StreetName", c.street1());
    if (c.street2() != null && !c.street2().isEmpty()) {
      text(address, "StreetName", c.street2());
    }
    text(address, "City", c.city());
    text(address, "State", c.state());
    text(address, "ZipCode", c.zip());
    text(address, "Country", c.country());
    text(info, "Email", c.email());
    text(info, "Phone", c.phone());
  }

  private static void card(Element parent, OrderCard card) {
    text(parent, "CardNumber", card.maskedNumber());
    text(parent, "CardType", card.type());
    text(parent, "ExpiryDate", card.expiry());
  }

  private static void line(Element parent, OrderLine line) {
    text(parent, "CategoryId", line.categoryId());
    text(parent, "ProductId", line.productId());
    text(parent, "ItemId", line.itemId());
    text(parent, "LineNum", line.lineNumber());
    text(parent, "Quantity", Integer.toString(line.quantity()));
    text(parent, "UnitPrice", line.unitPrice().amount().toPlainString());
  }

  private static Element append(Element parent, String name) {
    Element child = parent.getOwnerDocument().createElement(name);
    parent.appendChild(child);
    return child;
  }

  /** A null value is an empty element (design-spec §5). */
  private static void text(Element parent, String name, String value) {
    append(parent, name).setTextContent(value == null ? "" : xmlSafe(value));
  }

  /**
   * Drops the characters XML 1.0 cannot carry (control characters, lone surrogates, U+FFFE and
   * U+FFFF). Free text from a form or the API may hold them, and one such character would fail the
   * DTD check after the user already has the confirmation, leaving the hand-off to fail again on
   * every restart.
   */
  static String xmlSafe(String value) {
    StringBuilder out = new StringBuilder(value.length());
    value
        .codePoints()
        .filter(c ->
            c == 0x9
                || c == 0xA
                || c == 0xD
                || (c >= 0x20 && c <= 0xD7FF)
                || (c >= 0xE000 && c <= 0xFFFD)
                || (c >= 0x10000 && c <= 0x10FFFF))
        .forEach(out::appendCodePoint);
    return out.toString();
  }

  private static String serialize(Document doc) {
    try {
      TransformerFactory factory = TransformerFactory.newInstance();
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
      Transformer transformer = factory.newTransformer();
      transformer.setOutputProperty(OutputKeys.METHOD, "xml");
      transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
      transformer.setOutputProperty(OutputKeys.INDENT, "yes");
      transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
      transformer.setOutputProperty(OutputKeys.DOCTYPE_PUBLIC, PUBLIC_ID);
      transformer.setOutputProperty(OutputKeys.DOCTYPE_SYSTEM, SYSTEM_ID);
      StringWriter out = new StringWriter();
      transformer.transform(new DOMSource(doc), new StreamResult(out));
      return out.toString();
    } catch (TransformerException ex) {
      throw new IllegalStateException("PurchaseOrder XML could not be written", ex);
    }
  }

  /** Any DTD violation is an error, not a warning to log (a warning would print the markup). */
  private static final class Strict implements ErrorHandler {
    @Override
    public void warning(SAXParseException e) {
      // DTD warnings carry no data and do not make the document invalid.
    }

    @Override
    public void error(SAXParseException e) throws SAXException {
      throw e;
    }

    @Override
    public void fatalError(SAXParseException e) throws SAXException {
      throw e;
    }
  }
}
