package com.example.petstore.contract.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.contract.support.LegacyText;
import com.example.petstore.contract.support.OutboxAwait;
import com.example.petstore.order.PurchaseOrderOutbox;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Journey: browse → cart → sign on → checkout, in a real browser (ADR-0022), ending in FR-59's
 * order-complete screen and one hand-off.
 *
 * <p>Legacy flow: {@code P/docroot/main.jsp:48} (FISH), {@code category.jsp}, {@code
 * product.jsp:80-115} (Add to Cart), {@code cart.jsp:106-108} (Check Out), {@code
 * signon-config.xml:66-71} (sign-on required), {@code enter_order_information.jsp}, {@code
 * order_completed.jsp:45-55}. Seed: FI-SW-01/EST-1 ({@code Populate-UTF8.xml:278,552}); j2ee's
 * account (:116-142).
 */
@Tag("order")
@Tag("parity")
class CheckoutJourneyContractTest extends JourneyContract {

  CheckoutJourneyContractTest(@LocalServerPort int port, PurchaseOrderOutbox outbox) {
    super(port, outbox);
  }

  @Test
  @DisplayName("[FR-59] journey: browse, add to cart, sign on at checkout, place the order")
  void browseCartSignOnCheckout() throws Exception {
    inBrowser(page -> {
      page.navigate(base + "/main.screen");
      page.locator("a[href*='category.screen?category_id=FISH']").first().click();
      page.locator("a[href*='product_id=FI-SW-01']").first().click();
      submit(
          page, "form[action*='cart.do']:has(input[value='EST-1']), form[action*='itemId=EST-1']");
      assertThat(page.url()).contains("cart.screen");

      page.locator("a[href*='enter_order_information.screen']").first().click();
      // Sign-on form at the same URL (FR-24); DEMO VALUES.
      page.fill("input[name=j_username]", "j2ee");
      page.fill("input[name=j_password]", DEMO_PASSWORD);
      submit(page, "form[action*='j_signon_check']");
      assertThat(page.url()).contains("enter_order_information.screen");

      // j2ee's stored state CA is not in the list (design-spec §8): choose California.
      page.selectOption("select[name=state_or_province_a]", "California");
      page.selectOption("select[name=state_or_province_b]", "California");
      submit(page, "form[action*='order.do']");

      String text = text(page);
      assertThat(text).contains(LegacyText.get("en_US", "order_complete.heading"));
      assertThat(Pattern.compile("\\b1001\\d+\\b").matcher(text).find()).isTrue();
    });

    assertThat(OutboxAwait.documents(outbox, 1)).hasSize(1);
  }
}
