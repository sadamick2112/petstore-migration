package com.example.petstore.testsupport.fixtures;

import java.util.Iterator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;

/**
 * Factory-shaped fixtures for {@code ContractFactoryRuleTests}. Never executed: see {@link
 * FixtureCase}. Tags and names are valid, so only the factory rule can break.
 */
@Tag("parity")
@Tag("order")
public class FactoryFixtures {

  @FixtureCase
  @DisplayName("[FR-63] stream of tests")
  Stream<DynamicTest> streamOfTests() {
    return Stream.empty();
  }

  @FixtureCase
  @DisplayName("[FR-63] list of tests")
  List<DynamicTest> listOfTests() {
    return List.of();
  }

  @FixtureCase
  @DisplayName("[FR-63] iterator of tests")
  Iterator<DynamicTest> iteratorOfTests() {
    return List.<DynamicTest>of().iterator();
  }

  @FixtureCase
  @DisplayName("[FR-63] array of tests")
  DynamicTest[] arrayOfTests() {
    return new DynamicTest[0];
  }

  @FixtureCase
  @DisplayName("[FR-63] wildcard of tests")
  Stream<? extends DynamicTest> wildcardOfTests() {
    return Stream.empty();
  }

  @FixtureCase
  @DisplayName("[FR-63] stream of nodes")
  Stream<DynamicNode> streamOfNodes() {
    return Stream.empty();
  }

  @FixtureCase
  @DisplayName("[FR-63] list of containers")
  List<DynamicContainer> listOfContainers() {
    return List.of();
  }

  @FixtureCase
  @DisplayName("[FR-63] single container")
  DynamicContainer singleContainer() {
    return DynamicContainer.dynamicContainer("x", Stream.empty());
  }

  @FixtureCase
  @DisplayName("[FR-63] plain test")
  void plainTest() {}
}
