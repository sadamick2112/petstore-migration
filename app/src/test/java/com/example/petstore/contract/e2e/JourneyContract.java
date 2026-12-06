package com.example.petstore.contract.e2e;

import com.example.petstore.contract.support.FixedTestBeans;
import com.example.petstore.order.PurchaseOrderOutbox;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import java.util.function.Consumer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Browser journeys (ADR-0022, design-spec §13 "E2E"): the app on a random port with the {@code
 * test} profile and {@link FixedTestBeans}, driven by Playwright (headless Chromium). The database
 * and outbox are reset before each class by the global {@code FlywayResetExtension}. Run with
 * {@code ./mvnw verify -Pe2e}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(FixedTestBeans.class)
abstract class JourneyContract {

  /** DEMO VALUE ONLY: the legacy demo password ({@code Populate-UTF8.xml:72-84}). */
  static final String DEMO_PASSWORD = "j2ee";

  final String base;
  final PurchaseOrderOutbox outbox;

  JourneyContract(@LocalServerPort int port, PurchaseOrderOutbox outbox) {
    this.base = "http://localhost:" + port + "/petstore";
    this.outbox = outbox;
  }

  /** Runs a journey in a fresh browser (one cookie jar per journey). */
  void inBrowser(Consumer<Page> journey) {
    try (Playwright playwright = Playwright.create();
        Browser browser =
            playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true))) {
      journey.accept(browser.newContext().newPage());
    }
  }

  /** Submits a form by its submit control (a button or an input of type submit). */
  static void submit(Page page, String formSelector) {
    page.locator(formSelector).first().locator("button, input[type=submit]").first().click();
  }

  /** The visible text of the page, whitespace collapsed. */
  static String text(Page page) {
    return page.locator("body").innerText().replaceAll("\\s+", " ");
  }
}
