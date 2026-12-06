package com.example.petstore.shared.internal;

import com.example.petstore.shared.CorrelationIdSupplier;
import com.example.petstore.shared.CurrentLocale;
import com.example.petstore.shared.NonceSource;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/** Wiring of the {@code shared} module (design-spec §1, §7, §10, §11). */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LocaleSettings.class)
class SharedWebConfig {

  /** The name {@code localeResolver} is what {@code DispatcherServlet} looks up. */
  @Bean(name = "localeResolver")
  PetstoreLocaleResolver localeResolver(LocaleSettings settings) {
    return new PetstoreLocaleResolver(settings);
  }

  @Bean
  CurrentLocale currentLocale(PetstoreLocaleResolver resolver, LocaleSettings settings) {
    return new RequestCurrentLocale(resolver, settings);
  }

  @Bean
  CorrelationIdSupplier uuidCorrelationIdSupplier() {
    return new UuidCorrelationIdSupplier();
  }

  @Bean
  NonceSource secureRandomNonceSource() {
    return new SecureRandomNonceSource();
  }

  /** Runs before the Spring Security chain, so even a rejected request has an ID in the MDC. */
  @Bean
  FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter(CorrelationIdSupplier supplier) {
    FilterRegistrationBean<CorrelationIdFilter> registration =
        new FilterRegistrationBean<>(new CorrelationIdFilter(supplier));
    registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
    return registration;
  }

  @Bean
  MoneyDialect moneyDialect() {
    return new MoneyDialect(new MoneyFormat());
  }

  @Bean
  Clock clock(@Value("${petstore.time-zone}") String timeZone) {
    return Clock.system(ZoneId.of(timeZone));
  }
}
