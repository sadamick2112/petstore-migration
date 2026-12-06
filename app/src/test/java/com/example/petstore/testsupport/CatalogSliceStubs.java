package com.example.petstore.testsupport;

import com.example.petstore.catalog.CatalogService;
import com.example.petstore.catalog.Page;
import com.example.petstore.shared.CurrentLocale;
import java.util.List;
import java.util.Locale;
import org.mockito.Mockito;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Stubs for {@code @WebMvcTest} slices that are not about the catalog. The catalog's controllers
 * and its sidebar advice are part of every web slice (T-CATALOG); this gives them an empty catalog
 * and the default locale. Import it with {@code @Import(CatalogSliceStubs.class)}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class CatalogSliceStubs {

  @Bean
  CatalogService emptyCatalog() {
    return Mockito.mock(
        CatalogService.class,
        invocation ->
            invocation.getMethod().getReturnType() == Page.class
                ? new Page<>(List.of(), 0, false)
                : null);
  }

  /** Only added when the slice has no locale bean of its own (the shared config provides one). */
  @Bean
  @org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean(CurrentLocale.class)
  CurrentLocale defaultLocale() {
    return new CurrentLocale() {
      @Override
      public Locale get() {
        return Locale.US;
      }

      @Override
      public void set(String code) {}
    };
  }
}
