package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.shared.Money;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.StringTemplateResolver;

/** {@code #money.format(m)} and the price markup of design-spec §7. */
class MoneyDialectTests {

  private String render(String template, Locale locale, Money money) {
    SpringTemplateEngine engine = new SpringTemplateEngine();
    engine.setTemplateResolver(new StringTemplateResolver());
    engine.addDialect(new MoneyDialect(new MoneyFormat()));
    Context context = new Context(locale);
    context.setVariable("m", money);
    return engine.process(template, context);
  }

  @Test
  void formatIsAvailableAsAnExpressionObject() {
    String html =
        render(
            "<span th:text=\"${#money.format(m)}\">x</span>", Locale.US, Money.of("16.5", "USD"));

    assertThat(html).isEqualTo("<span>$16.50</span>");
  }

  @Test
  void theDesignMarkupCarriesAmountAndCurrency() {
    String html =
        render(
            "<span class=\"price\""
                + " th:attr=\"data-amount=${m.amount.toPlainString()},data-currency=${m.currency}\""
                + " th:text=\"${#money.format(m)}\">x</span>",
            Locale.JAPAN,
            Money.of("1951", "JPY"));

    assertThat(html).contains("data-amount=\"1951\"").contains("data-currency=\"JPY\"");
  }
}
