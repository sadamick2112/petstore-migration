package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.mongodb.client.MongoClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Outside the {@code mongo} profile the app is H2-only (ADR-0024 addendum 2026-12-06): no MongoDB
 * client, template or repository, and the catalog reads through the JPA repository.
 */
@SpringBootTest
@ActiveProfiles("test")
class MongoDisabledByDefaultTests {

  private final ApplicationContext context;

  MongoDisabledByDefaultTests(ApplicationContext context) {
    this.context = context;
  }

  @Test
  void hasNoMongoBeans() {
    assertThat(context.getBeanNamesForType(MongoClient.class)).isEmpty();
    assertThat(context.getBeanNamesForType(MongoTemplate.class)).isEmpty();
    assertThat(context.getBeanNamesForType(MongoCatalogRepository.class)).isEmpty();
    assertThat(context.getBeanNamesForType(MongoCatalogSeedCallback.class)).isEmpty();
  }

  @Test
  void theCatalogRepositoryIsTheJpaOne() {
    assertThat(context.getBean(CatalogRepository.class))
        .isNotInstanceOf(MongoCatalogRepository.class);
  }
}
