package com.example.petstore.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/** The production clock follows {@code petstore.time-zone} (design-spec §11). */
class ClockConfigTests {

  @Test
  void usesTheConfiguredZone() {
    assertThat(new SharedWebConfig().clock("Asia/Tokyo").getZone())
        .isEqualTo(ZoneId.of("Asia/Tokyo"));
  }
}
