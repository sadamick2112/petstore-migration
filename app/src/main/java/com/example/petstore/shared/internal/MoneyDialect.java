package com.example.petstore.shared.internal;

import com.example.petstore.shared.Money;
import java.util.Locale;
import java.util.Set;
import org.thymeleaf.context.IExpressionContext;
import org.thymeleaf.dialect.AbstractDialect;
import org.thymeleaf.dialect.IExpressionObjectDialect;
import org.thymeleaf.expression.IExpressionObjectFactory;

/** Adds the {@code #money} expression object: {@code #money.format(m)} (design-spec §7). */
class MoneyDialect extends AbstractDialect implements IExpressionObjectDialect {

  private static final String NAME = "money";

  private final MoneyFormat format;

  MoneyDialect(MoneyFormat format) {
    super("Money");
    this.format = format;
  }

  @Override
  public IExpressionObjectFactory getExpressionObjectFactory() {
    return new IExpressionObjectFactory() {
      @Override
      public Set<String> getAllExpressionObjectNames() {
        return Set.of(NAME);
      }

      @Override
      public Object buildObject(IExpressionContext context, String expressionObjectName) {
        return new Formatter(format, context.getLocale());
      }

      @Override
      public boolean isCacheable(String expressionObjectName) {
        return false;
      }
    };
  }

  /** The {@code #money} object, bound to the locale of the template context. */
  public static final class Formatter {

    private final MoneyFormat format;
    private final Locale locale;

    Formatter(MoneyFormat format, Locale locale) {
      this.format = format;
      this.locale = locale;
    }

    public String format(Money money) {
      return format.format(money, locale);
    }
  }
}
