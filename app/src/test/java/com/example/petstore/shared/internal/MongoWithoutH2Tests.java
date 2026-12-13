package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.test.context.ActiveProfiles;

/**
 * On {@code mongo} no relational database starts: no DataSource, no JPA, and the Flyway bean the
 * locked reset needs has no database behind it. The event registry is MongoDB's (T-MONGO-NOH2,
 * design-spec §14.1). Needs Docker: runs with {@code ./mvnw verify -Pmongo}.
 */
@Tag("mongo")
@SpringBootTest
@ActiveProfiles({"test", "mongo"})
class MongoWithoutH2Tests {

  private final ApplicationContext context;

  MongoWithoutH2Tests(ApplicationContext context) {
    this.context = context;
  }

  @Test
  void thereIsNoRelationalDatabase() {
    assertThat(context.getBeanNamesForType(DataSource.class)).isEmpty();
    assertThat(context.getBeanNamesForType(EntityManagerFactory.class)).isEmpty();
  }

  @Test
  void theFlywayBeanHasNoDatabase() {
    assertThat(context.getBean(Flyway.class).getConfiguration().getDataSource()).isNull();
  }

  @Test
  void theEventRegistryIsStoredInMongoDb() {
    assertThat(context.getBean(EventPublicationRepository.class).getClass().getName())
        .startsWith("org.springframework.modulith.events.mongodb.");
  }
}
