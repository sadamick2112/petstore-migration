package com.example.petstore.customer.internal;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.config.YamlMapFactoryBean;
import org.springframework.core.io.Resource;

/** The labeled demo customers of {@code db/seed/demo-accounts.yml} (design-spec §6). */
final class DemoCustomers {

  /** Demo values only; the card number is shown by no {@code toString}. */
  record DemoCustomer(
      String username,
      String familyName,
      String givenName,
      String street1,
      String street2,
      String city,
      String state,
      String zip,
      String country,
      String email,
      String phone,
      String cardNumber,
      String cardType,
      String cardExpiry,
      String preferredLanguage,
      String favoriteCategory,
      boolean myList,
      boolean banner) {

    @Override
    public String toString() {
      return "DemoCustomer[username=" + username + ", cardNumber=****]";
    }
  }

  private DemoCustomers() {}

  static List<DemoCustomer> customers(Resource yaml) {
    YamlMapFactoryBean factory = new YamlMapFactoryBean();
    factory.setResources(yaml);
    Map<String, Object> root = factory.getObject();
    if (root == null || !(root.get("customers") instanceof List<?> entries)) {
      throw new IllegalStateException("No customers in " + yaml.getDescription());
    }
    return entries.stream().map(entry -> customer((Map<?, ?>) entry)).toList();
  }

  private static DemoCustomer customer(Map<?, ?> c) {
    return new DemoCustomer(
        text(c, "username"),
        text(c, "family-name"),
        text(c, "given-name"),
        text(c, "street1"),
        text(c, "street2"),
        text(c, "city"),
        text(c, "state"),
        text(c, "zip"),
        text(c, "country"),
        text(c, "email"),
        text(c, "phone"),
        text(c, "card-number"),
        text(c, "card-type"),
        text(c, "card-expiry"),
        text(c, "preferred-language"),
        text(c, "favorite-category"),
        Boolean.parseBoolean(text(c, "my-list")),
        Boolean.parseBoolean(text(c, "banner")));
  }

  private static String text(Map<?, ?> map, String key) {
    Object value = map.get(key);
    return value == null ? null : String.valueOf(value);
  }
}
