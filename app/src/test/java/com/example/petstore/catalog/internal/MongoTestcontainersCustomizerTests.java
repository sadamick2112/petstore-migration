package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.MergedContextConfiguration;

/** The test wiring of the MongoDB spike (ADR-0024 addendum 2026-12-06), without Docker. */
class MongoTestcontainersCustomizerTests {

  private static GenericApplicationContext contextWith(String... profiles) {
    GenericApplicationContext context = new GenericApplicationContext();
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles(profiles);
    context.setEnvironment(environment);
    return context;
  }

  private final MongoTestcontainersCustomizerFactory factory =
      new MongoTestcontainersCustomizerFactory();

  @Test
  void addsTheContainerConfigurationWhenMongoIsActive() {
    GenericApplicationContext context = contextWith("test", "mongo");

    factory
        .createContextCustomizer(Object.class, List.of())
        .customizeContext(context, Mockito.mock(MergedContextConfiguration.class));

    assertThat(context.getBeanDefinition("mongoTestcontainersConfiguration").getBeanClassName())
        .isEqualTo(MongoTestcontainersConfiguration.class.getName());
  }

  @Test
  void addsNothingWithoutTheMongoProfile() {
    GenericApplicationContext context = contextWith("test");

    factory
        .createContextCustomizer(Object.class, List.of())
        .customizeContext(context, Mockito.mock(MergedContextConfiguration.class));

    assertThat(context.getBeanDefinitionNames()).isEmpty();
  }

  @Test
  void customizersAreEqualSoContextsStayCached() {
    assertThat(factory.createContextCustomizer(Object.class, List.of()))
        .isEqualTo(factory.createContextCustomizer(String.class, List.of()))
        .hasSameHashCodeAs(factory.createContextCustomizer(String.class, List.of()));
  }
}
