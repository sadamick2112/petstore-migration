package com.example.petstore.shared.internal;

import java.util.List;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Event;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * On {@code mongo & dev} no Flyway runs, so this fires the modules' {@code afterMigrate} callbacks
 * at startup instead: the catalog is reloaded and missing demo accounts are added, as before
 * (design-spec §14.1, T-MONGO-NOH2). The callbacks ignore the Flyway context, so it is null.
 */
@Component
@Profile("mongo & dev")
class MongoDemoDataRunner implements ApplicationRunner {

  private final List<Callback> callbacks;

  MongoDemoDataRunner(List<Callback> callbacks) {
    this.callbacks = callbacks;
  }

  @Override
  public void run(ApplicationArguments args) {
    for (Callback callback : callbacks) {
      if (callback.supports(Event.AFTER_MIGRATE, null)) {
        callback.handle(Event.AFTER_MIGRATE, null);
      }
    }
  }
}
