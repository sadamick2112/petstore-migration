package com.example.petstore.signon.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.signon.DuplicateUsernameException;
import com.example.petstore.signon.UserRegistration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/**
 * The {@code signon_user} table with the test profile's demo seed: BCrypt hashes (NFR-10), the user
 * store, registration and the single {@code UserDetailsService} (T-SIGNON acceptance 7).
 */
@SpringBootTest
@ActiveProfiles("test")
class SignonDataIntegrationTests {

  private final JdbcTemplate jdbc;
  private final PasswordEncoder encoder;
  private final UserDetailsService userDetails;
  private final UserRegistration registration;
  private final List<UserDetailsService> allUserDetailsServices;

  SignonDataIntegrationTests(
      JdbcTemplate jdbc,
      PasswordEncoder encoder,
      UserDetailsService userDetails,
      UserRegistration registration,
      List<UserDetailsService> allUserDetailsServices) {
    this.jdbc = jdbc;
    this.encoder = encoder;
    this.userDetails = userDetails;
    this.registration = registration;
    this.allUserDetailsServices = allUserDetailsServices;
  }

  @Test
  void theFourDemoUsersAreSeeded() {
    List<String> names =
        jdbc.queryForList("SELECT username FROM signon_user ORDER BY username", String.class);

    assertThat(names).contains("j2ee", "j2ee-ja", "j2ee-zh", "shopper");
  }

  @Test
  void everyStoredPasswordIsABCryptHashNotThePassword() {
    List<String> hashes = jdbc.queryForList("SELECT password_hash FROM signon_user", String.class);

    assertThat(hashes)
        .isNotEmpty()
        .allSatisfy(h -> assertThat(h).matches("\\$2[aby]\\$\\d\\d\\$.{53}"));
    assertThat(hashes).doesNotContain("j2ee");
  }

  @Test
  void aDemoHashMatchesTheDemoPassword() {
    UserDetails user = userDetails.loadUserByUsername("shopper");

    assertThat(encoder.matches("j2ee", user.getPassword())).isTrue();
    assertThat(encoder.matches("J2EE", user.getPassword())).isFalse();
  }

  @Test
  void userNamesAreMatchedExactly() {
    assertThatThrownBy(() -> userDetails.loadUserByUsername("J2EE"))
        .isInstanceOf(UsernameNotFoundException.class);
  }

  @Test
  void anUnknownUserIsNotFoundWithoutRevealingTheName() {
    assertThatThrownBy(() -> userDetails.loadUserByUsername("nobody-here"))
        .isInstanceOf(UsernameNotFoundException.class)
        .hasMessageNotContaining("nobody-here");
  }

  @Test
  void registeringAnExistingNameIsRejectedAndLeavesTheHashAlone() {
    String before = userDetails.loadUserByUsername("j2ee").getPassword();

    assertThatThrownBy(() -> registration.register("j2ee", encoder.encode("other")))
        .isInstanceOf(DuplicateUsernameException.class)
        .hasMessageNotContaining("j2ee");

    assertThat(userDetails.loadUserByUsername("j2ee").getPassword()).isEqualTo(before);
  }

  @Test
  void aRegisteredUserCanBeLoaded() {
    registration.register("integration-new-user", encoder.encode("pw"));

    UserDetails user = userDetails.loadUserByUsername("integration-new-user");
    assertThat(encoder.matches("pw", user.getPassword())).isTrue();
    jdbc.update("DELETE FROM signon_user WHERE username = ?", "integration-new-user");
  }

  @Test
  void ourUserStoreIsTheOnlyUserDetailsServiceSoBootGeneratesNoPassword() {
    assertThat(allUserDetailsServices).hasSize(1);
    assertThat(allUserDetailsServices.get(0)).isInstanceOf(RepositoryUserDetailsService.class);
  }
}
