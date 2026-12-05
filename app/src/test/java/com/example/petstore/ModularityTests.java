package com.example.petstore;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** Module structure from design-spec §1 and ADR-0002. */
class ModularityTests {

  /** The design-spec §1 module graph: each module and the modules it may depend on. */
  private static final Map<String, Set<String>> DESIGN_GRAPH =
      Map.of(
          "shared", Set.of(),
          "catalog", Set.of("shared"),
          "cart", Set.of("catalog", "shared"),
          "signon", Set.of("shared"),
          "customer", Set.of("signon", "catalog", "shared"),
          "order", Set.of("cart", "customer", "shared"));

  private final ApplicationModules modules = ApplicationModules.of(PetstoreApplication.class);

  @Test
  void modulesRespectTheirBoundaries() {
    modules.verify();
  }

  @Test
  void theSixModulesOfTheDesignExist() {
    assertThat(modules.stream().map(ApplicationModule::getIdentifier).map(Object::toString))
        .containsExactlyInAnyOrderElementsOf(DESIGN_GRAPH.keySet());
  }

  @Test
  void eachModuleDeclaresExactlyItsDesignDependencies() throws ClassNotFoundException {
    for (var entry : DESIGN_GRAPH.entrySet()) {
      var packageInfo = Class.forName("com.example.petstore." + entry.getKey() + ".package-info");
      var annotation =
          packageInfo.getAnnotation(org.springframework.modulith.ApplicationModule.class);

      assertThat(annotation).as("@ApplicationModule on module %s", entry.getKey()).isNotNull();
      assertThat(annotation.allowedDependencies())
          .as("allowed dependencies of module %s", entry.getKey())
          .containsExactlyInAnyOrderElementsOf(entry.getValue());
    }
  }
}
