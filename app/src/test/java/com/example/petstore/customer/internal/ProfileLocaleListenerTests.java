package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.customer.ContactInfo;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.customer.ProfileView;
import com.example.petstore.shared.CurrentLocale;
import com.example.petstore.signon.SignedOn;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Sign-on and sign-up set the session locale from the profile (FR-18, design-spec §5). */
class ProfileLocaleListenerTests {

  private final List<String> set = new ArrayList<>();
  private final CurrentLocale locale =
      new CurrentLocale() {
        @Override
        public Locale get() {
          return Locale.US;
        }

        @Override
        public void set(String code) {
          set.add(code);
        }
      };

  private static CustomerView customer(String language) {
    return new CustomerView(
        "u", ContactInfo.empty(), "", "", "", "", new ProfileView(language, "FISH", true, true));
  }

  @Test
  void setsThePreferredLanguage() {
    new ProfileLocaleListener(
            new StubCustomerService(user -> Optional.of(customer("ja_JP"))), locale)
        .on(new SignedOn("j2ee-ja"));

    assertThat(set).containsExactly("ja_JP");
  }

  @Test
  void leavesTheLocaleAloneForAUserWithoutAnAccount() {
    new ProfileLocaleListener(new StubCustomerService(user -> Optional.empty()), locale)
        .on(new SignedOn("nobody"));

    assertThat(set).isEmpty();
  }
}
