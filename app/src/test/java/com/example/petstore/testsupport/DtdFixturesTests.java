package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.ClassPathResource;

/**
 * The PurchaseOrder 1.1 DTD fixtures are present with their Sun copyright header (design-spec §5,
 * T-CT-BASE criterion 3). They are byte copies of {@code
 * legacy/petstore1.3.1_02/src/components/<component>/src/com/sun/j2ee/blueprints/<component>/rsrc/schemas/}.
 */
class DtdFixturesTests {

  @ParameterizedTest(name = "{0}.dtd")
  @CsvSource({
    "PurchaseOrder, <!ELEMENT PurchaseOrder (OrderId, UserId, EmailId, OrderDate,",
    "ContactInfo, <!ELEMENT ContactInfo",
    "Address, <!ELEMENT Address",
    "CreditCard, <!ELEMENT CreditCard",
    "LineItem, <!ELEMENT LineItem"
  })
  void isPresentWithTheSunHeader(String name, String declaration) throws IOException {
    String dtd =
        new ClassPathResource("contract/dtd/" + name + ".dtd")
            .getContentAsString(StandardCharsets.US_ASCII);

    assertThat(dtd.stripLeading())
        .startsWith("<!--\n Copyright 2002 Sun Microsystems, Inc. All rights reserved.");
    assertThat(dtd).contains("Neither the name of Sun Microsystems, Inc.").contains(declaration);
  }
}
