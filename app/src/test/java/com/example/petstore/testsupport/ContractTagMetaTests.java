package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.platform.commons.support.ReflectionSupport;

/**
 * Enforces the contract-test tag and display-name rules (ADR-0022 addenda, design-spec §13). Tags
 * are not in the JUnit XML, so the equivalence report cannot check them.
 */
class ContractTagMetaTests {

  private static final String CONTRACT_PACKAGE = "com.example.petstore.contract";

  @Test
  void everyContractTestFollowsTheTagAndNameRules() {
    List<Class<?>> classes =
        ReflectionSupport.findAllClassesInPackage(CONTRACT_PACKAGE, type -> true, name -> true);

    assertThat(ContractTagRules.check(classes)).isEmpty();
  }
}
