package com.example.petstore.catalog.internal;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * The MongoDB of the {@code mongo} test contexts (ADR-0024 addendum 2026-12-06): one container per
 * cached context, started and stopped with it; Boot connects to it through {@code
 * ServiceConnection}. Added by {@link MongoTestcontainersCustomizerFactory}.
 */
@TestConfiguration(proxyBeanMethods = false)
class MongoTestcontainersConfiguration {

  static final DockerImageName IMAGE = DockerImageName.parse("mongo:8.0");

  @Bean
  @ServiceConnection
  MongoDBContainer mongoDbContainer() {
    return new MongoDBContainer(IMAGE);
  }
}
