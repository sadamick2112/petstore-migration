package com.example.petstore.signon.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;

/** The labeled demo accounts file (design-spec §6). */
class DemoAccountsTests {

  @Test
  void theSeedFileHasTheFourLegacyDemoUsers() {
    var users = DemoAccounts.users(new ClassPathResource("db/seed/demo-accounts.yml"));

    assertThat(users)
        .extracting(DemoAccounts.DemoUser::username)
        .containsExactly("j2ee", "j2ee-ja", "shopper", "j2ee-zh");
  }

  @Test
  void aFileWithoutUsersIsRejected() {
    var empty = new ByteArrayResource("other: 1\n".getBytes(StandardCharsets.UTF_8));

    assertThatThrownBy(() -> DemoAccounts.users(empty)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void toStringHidesThePassword() {
    assertThat(new DemoAccounts.DemoUser("u", "secret-demo").toString())
        .doesNotContain("secret-demo");
  }
}
