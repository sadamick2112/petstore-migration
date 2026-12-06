package com.example.petstore.contract.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.order.PurchaseOrderOutbox;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Journeys: sign-up (FR-39, ADR-0009) and locale switch (FR-16, ADR-0018), in a real browser
 * (ADR-0022).
 *
 * <p>Legacy: {@code P/docroot/signon.jsp:131-183} (new-customer form), {@code create_customer.jsp},
 * {@code P/docroot/WEB-INF/mappings.xml:86-93}; {@code banner.jsp:72-110} (locale flags), {@code
 * ClientStateTag.java:123-160} (return to the same page). Texts: {@code
 * contract/text/<locale>.tsv}.
 */
@Tag("order")
@Tag("deviation")
class SignUpAndLocaleJourneyContractTest extends JourneyContract {

  SignUpAndLocaleJourneyContractTest(@LocalServerPort int port, PurchaseOrderOutbox outbox) {
    super(port, outbox);
  }

  @Test
  @DisplayName("[FR-39][ADR-0009] journey: sign up and end signed on at main.screen")
  void signUp() {
    inBrowser(page -> {
      page.navigate(base + "/signon.screen");
      String newCustomer = "form[action*='createuser.do']";
      page.fill(newCustomer + " input[name=j_username]", "journeyuser");
      page.fill(newCustomer + " input[name=j_password]", "pw-for-tests");
      page.fill(newCustomer + " input[name=j_password_2]", "pw-for-tests");
      submit(page, newCustomer);

      String account = "form[action*='createcustomer.do']";
      // Demo pre-fill covers the contact fields (create_customer.jsp:56-121); the demo card
      // number does not meet design-spec §8, so a valid test number is typed.
      page.fill(account + " input[name=credit_card_number]", "4111 1111 1111 1111");
      page.selectOption(account + " select[name=state_or_province_a]", "California");
      // Legacy create_customer.jsp:185-187 marks both en_US and zh_CN selected; choose explicitly
      // so the journey does not depend on a pre-selection.
      page.selectOption(account + " select[name=language]", "en_US");
      submit(page, account);

      assertThat(page.url()).contains("main.screen");
      assertThat(text(page)).contains(LegacyText.get("en_US", "banner.sign_out"));
    });
  }

  @Test
  @DisplayName("[FR-16][ADR-0018] journey: switch locale and stay on the same page")
  void switchLocaleStaysOnThePage() {
    inBrowser(page -> {
      page.navigate(base + "/main.screen");
      page.locator("a[href*='changelocale.do?locale=ja_JP']").first().click();
      // main.title is the page <title> in legacy (screendefinitions_ja_JP.xml:46), not body text.
      assertThat(page.title()).contains(LegacyText.get("ja_JP", "main.title"));

      page.locator("a[href*='category.screen?category_id=FISH']").first().click();
      page.locator("a[href*='changelocale.do?locale=zh_CN']").first().click();
      assertThat(page.url()).contains("category.screen").contains("category_id=FISH");
      assertThat(text(page)).contains(LegacyText.get("zh_CN", "category.heading"));
    });
  }
}
