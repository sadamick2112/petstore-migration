package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.testsupport.ContractTagRules.Violation;
import com.example.petstore.testsupport.fixtures.FactoryFixtures;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A contract {@code @TestFactory} returns only {@code DynamicTest}s (ADR-0022 addendum, T-CT-BASE
 * S5 probe): with the phrased-name reporter a {@code DynamicContainer}'s own name leads the JUnit
 * XML name, so its tests could drop out of the equivalence report.
 */
class ContractFactoryRuleTests {

  private static List<String> rulesBrokenBy(String method) {
    return ContractTagRules.check(List.of(FactoryFixtures.class)).stream()
        .filter(v -> v.test().equals(FactoryFixtures.class.getName() + "#" + method))
        .map(Violation::rule)
        .toList();
  }

  @Test
  void factoriesOfDynamicTestsPass() {
    assertThat(rulesBrokenBy("streamOfTests")).isEmpty();
    assertThat(rulesBrokenBy("listOfTests")).isEmpty();
    assertThat(rulesBrokenBy("iteratorOfTests")).isEmpty();
    assertThat(rulesBrokenBy("arrayOfTests")).isEmpty();
    assertThat(rulesBrokenBy("wildcardOfTests")).isEmpty();
  }

  @Test
  void factoriesThatMayReturnContainersFail() {
    assertThat(rulesBrokenBy("streamOfNodes")).containsExactly(ContractTagRules.FLAT_FACTORY);
    assertThat(rulesBrokenBy("listOfContainers")).containsExactly(ContractTagRules.FLAT_FACTORY);
    assertThat(rulesBrokenBy("singleContainer")).containsExactly(ContractTagRules.FLAT_FACTORY);
  }

  @Test
  void voidTestsAreNotFactories() {
    assertThat(rulesBrokenBy("plainTest")).isEmpty();
  }
}
