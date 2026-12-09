package com.example.petstore.catalog.internal;

import java.util.List;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.AnnotatedBeanDefinitionReader;
import org.springframework.test.context.ContextConfigurationAttributes;
import org.springframework.test.context.ContextCustomizer;
import org.springframework.test.context.ContextCustomizerFactory;
import org.springframework.test.context.MergedContextConfiguration;

/**
 * Adds a MongoDB Testcontainer to every test context where the {@code mongo} profile is active,
 * including the locked contract tests, which cannot be annotated (ADR-0024 addendum 2026-12-06).
 * Registered in {@code META-INF/spring.factories}. Boot applies customizers after the environment
 * is prepared, so {@code spring.profiles.include=mongo} from {@code -Pmongo} is already visible.
 */
public class MongoTestcontainersCustomizerFactory implements ContextCustomizerFactory {

  static final String PROFILE = "mongo";

  @Override
  public ContextCustomizer createContextCustomizer(
      Class<?> testClass, List<ContextConfigurationAttributes> configAttributes) {
    return new Customizer();
  }

  /** Stateless, so equal for every test class and the context cache is unaffected. */
  record Customizer() implements ContextCustomizer {
    @Override
    public void customizeContext(
        ConfigurableApplicationContext context, MergedContextConfiguration mergedConfig) {
      if (context.getEnvironment().matchesProfiles(PROFILE)
          && context instanceof BeanDefinitionRegistry registry) {
        new AnnotatedBeanDefinitionReader(registry, context.getEnvironment())
            .register(MongoTestcontainersConfiguration.class);
      }
    }
  }
}
