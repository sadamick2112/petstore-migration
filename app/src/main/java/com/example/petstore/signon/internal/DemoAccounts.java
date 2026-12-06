package com.example.petstore.signon.internal;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.config.YamlMapFactoryBean;
import org.springframework.core.io.Resource;

/** The labeled demo users of {@code db/seed/demo-accounts.yml} (design-spec §6). */
final class DemoAccounts {

  /** Demo values only; the password is shown by no {@code toString}. */
  record DemoUser(String username, String password) {
    @Override
    public String toString() {
      return "DemoUser[username=" + username + ", password=****]";
    }
  }

  private DemoAccounts() {}

  static List<DemoUser> users(Resource yaml) {
    YamlMapFactoryBean factory = new YamlMapFactoryBean();
    factory.setResources(yaml);
    Map<String, Object> root = factory.getObject();
    if (root == null || !(root.get("users") instanceof List<?> entries)) {
      throw new IllegalStateException("No users in " + yaml.getDescription());
    }
    return entries.stream()
        .map(entry -> {
          Map<?, ?> user = (Map<?, ?>) entry;
          return new DemoUser(
              String.valueOf(user.get("username")), String.valueOf(user.get("password")));
        })
        .toList();
  }
}
