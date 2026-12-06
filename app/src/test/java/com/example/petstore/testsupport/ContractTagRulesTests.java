package com.example.petstore.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.testsupport.ContractTagRules.Violation;
import com.example.petstore.testsupport.fixtures.ContractTagFixtures;
import java.util.List;
import org.junit.jupiter.api.Test;

class ContractTagRulesTests {

  private static List<String> rulesBrokenBy(Class<?> fixture, String method) {
    return ContractTagRules.check(List.of(fixture)).stream()
        .filter(v -> v.test().equals(fixture.getName() + "#" + method))
        .map(Violation::rule)
        .toList();
  }

  private static List<String> methodTagged(String method) {
    return rulesBrokenBy(ContractTagFixtures.MethodTagged.class, method);
  }

  @Test
  void validParityDeviationAndRestNamesPass() {
    assertThat(methodTagged("validParity")).isEmpty();
    assertThat(methodTagged("validDeviation")).isEmpty();
    assertThat(methodTagged("validRestOnDeviation")).isEmpty();
    assertThat(methodTagged("validRestOnParity")).isEmpty();
  }

  @Test
  void needsExactlyOneOfParityOrDeviation() {
    assertThat(methodTagged("bothKinds")).containsExactly(ContractTagRules.ONE_KIND);
    assertThat(methodTagged("noKind")).containsExactly(ContractTagRules.ONE_KIND);
  }

  @Test
  void needsExactlyOneSliceTag() {
    assertThat(methodTagged("noSlice")).containsExactly(ContractTagRules.ONE_SLICE);
    assertThat(methodTagged("twoSlices")).containsExactly(ContractTagRules.ONE_SLICE);
  }

  @Test
  void deviationNameNeedsItsAdrFirstAndOnlyAdr0004After() {
    assertThat(methodTagged("deviationWithoutAdr"))
        .containsExactly(ContractTagRules.DEVIATION_NAME);
    assertThat(methodTagged("secondAdrNotRest")).containsExactly(ContractTagRules.DEVIATION_NAME);
    assertThat(methodTagged("restAdrFirst")).containsExactly(ContractTagRules.DEVIATION_NAME);
  }

  @Test
  void parityNameHasNoAdr() {
    assertThat(methodTagged("parityWithAdr")).containsExactly(ContractTagRules.PARITY_NAME);
  }

  @Test
  void needsADisplayNameWithAWellFormedPrefixAndText() {
    assertThat(methodTagged("noDisplayName")).containsExactly(ContractTagRules.DISPLAY_NAME);
    assertThat(methodTagged("badFrFormat")).containsExactly(ContractTagRules.PARITY_NAME);
    assertThat(methodTagged("noTextAfterPrefix")).containsExactly(ContractTagRules.PARITY_NAME);
  }

  @Test
  void ignoresMethodsThatAreNotTests() {
    assertThat(methodTagged("notATest")).isEmpty();
    assertThat(ContractTagRules.check(List.of(ContractTagFixtures.MethodTagged.class)))
        .extracting(Violation::test)
        .noneMatch(test -> test.endsWith("#notATest"));
  }

  @Test
  void inheritsTagsFromTheClassTheEnclosingClassAndTheSuperclass() {
    assertThat(ContractTagRules.check(List.of(ContractTagFixtures.ClassTagged.class))).isEmpty();
    assertThat(ContractTagRules.check(List.of(ContractTagFixtures.Outer.Inner.class))).isEmpty();
    assertThat(ContractTagRules.check(List.of(ContractTagFixtures.Sub.class))).isEmpty();
  }

  @Test
  void skipsAbstractClasses() {
    assertThat(ContractTagRules.check(List.of(ContractTagFixtures.Base.class))).isEmpty();
  }

  @Test
  void recognizesJupiterTestAnnotations() throws NoSuchMethodException {
    assertThat(
            ContractTagRules.isTest(
                ContractTagRulesTests.class.getDeclaredMethod("recognizesJupiterTestAnnotations")))
        .isTrue();
    assertThat(
            ContractTagRules.isTest(
                ContractTagRulesTests.class.getDeclaredMethod(
                    "rulesBrokenBy", Class.class, String.class)))
        .isFalse();
  }

  @Test
  void anEmptySetOfClassesHasNoViolations() {
    assertThat(ContractTagRules.check(List.of())).isEmpty();
  }
}
