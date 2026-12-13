package com.example.petstore.shared.internal;

import java.util.List;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Event;
import org.flywaydb.core.api.output.CleanResult;
import org.flywaydb.core.api.output.MigrateResult;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Test sources only, on {@code test & mongo}: the locked {@code FlywayResetExtension} needs a
 * {@link Flyway} bean and resets with {@code clean()} then {@code migrate()}. On {@code mongo}
 * there is no relational database, so this Flyway has none: {@code clean()} fires the modules'
 * {@code afterClean} callbacks and {@code migrate()} their {@code afterMigrate} ones, which reset
 * and reseed MongoDB (design-spec §14.1, T-MONGO-NOH2).
 */
@Configuration(proxyBeanMethods = false)
@Profile("test & mongo")
class MongoFlywayAdapterConfig {

  @Bean
  Flyway flyway(List<Callback> callbacks) {
    return new CallbackOnlyFlyway(callbacks);
  }

  /** A Flyway with no DataSource whose clean and migrate only fire the callbacks. */
  private static final class CallbackOnlyFlyway extends Flyway {

    private final List<Callback> callbacks;

    CallbackOnlyFlyway(List<Callback> callbacks) {
      super(Flyway.configure());
      this.callbacks = List.copyOf(callbacks);
    }

    @Override
    public CleanResult clean() {
      fire(Event.AFTER_CLEAN);
      return new CleanResult(null, "mongodb");
    }

    @Override
    public MigrateResult migrate() {
      fire(Event.AFTER_MIGRATE);
      return new MigrateResult(null, "mongodb", null, "mongodb");
    }

    private void fire(Event event) {
      for (Callback callback : callbacks) {
        if (callback.supports(event, null)) {
          callback.handle(event, null);
        }
      }
    }
  }
}
