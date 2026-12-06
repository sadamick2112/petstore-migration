package com.example.petstore.testsupport.fixtures;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;

/** Fixture classes for {@code ContractTagRulesTests}. Never executed: see {@link FixtureCase}. */
public final class ContractTagFixtures {

  private ContractTagFixtures() {}

  /** Tags on each method. */
  public static class MethodTagged {

    @FixtureCase
    @Tag("parity")
    @Tag("catalog")
    @DisplayName("[FR-01] shows the home page")
    void validParity() {}

    @FixtureCase
    @Tag("deviation")
    @Tag("catalog")
    @DisplayName("[FR-07][ADR-0019] matches an upper-case keyword")
    void validDeviation() {}

    @FixtureCase
    @Tag("deviation")
    @Tag("catalog")
    @DisplayName("[FR-07][ADR-0019][ADR-0004] searches over REST")
    void validRestOnDeviation() {}

    @FixtureCase
    @Tag("deviation")
    @Tag("catalog")
    @DisplayName("[FR-01][ADR-0004] lists categories over REST")
    void validRestOnParity() {}

    @FixtureCase
    @Tag("parity")
    @Tag("deviation")
    @Tag("catalog")
    @DisplayName("[FR-01] shows the home page")
    void bothKinds() {}

    @FixtureCase
    @Tag("catalog")
    @DisplayName("[FR-01] shows the home page")
    void noKind() {}

    @FixtureCase
    @Tag("parity")
    @DisplayName("[FR-01] shows the home page")
    void noSlice() {}

    @FixtureCase
    @Tag("parity")
    @Tag("catalog")
    @Tag("cart")
    @DisplayName("[FR-01] shows the home page")
    void twoSlices() {}

    @FixtureCase
    @Tag("deviation")
    @Tag("catalog")
    @DisplayName("[FR-07] matches an upper-case keyword")
    void deviationWithoutAdr() {}

    @FixtureCase
    @Tag("parity")
    @Tag("catalog")
    @DisplayName("[FR-01][ADR-0004] lists categories over REST")
    void parityWithAdr() {}

    @FixtureCase
    @Tag("deviation")
    @Tag("catalog")
    @DisplayName("[FR-07][ADR-0019][ADR-0010] searches")
    void secondAdrNotRest() {}

    @FixtureCase
    @Tag("deviation")
    @Tag("catalog")
    @DisplayName("[FR-07][ADR-0004][ADR-0019] searches")
    void restAdrFirst() {}

    @FixtureCase
    @Tag("parity")
    @Tag("catalog")
    void noDisplayName() {}

    @FixtureCase
    @Tag("parity")
    @Tag("catalog")
    @DisplayName("[FR-1] shows the home page")
    void badFrFormat() {}

    @FixtureCase
    @Tag("parity")
    @Tag("catalog")
    @DisplayName("[FR-01]")
    void noTextAfterPrefix() {}

    void notATest() {}
  }

  /** Tags on the class, inherited by its methods. */
  @Tag("parity")
  @Tag("cart")
  public static class ClassTagged {

    @FixtureCase
    @DisplayName("[FR-49] adds an item with quantity 1")
    void inheritsClassTags() {}
  }

  /** Tags on the enclosing class of a {@code @Nested} class. */
  @Tag("deviation")
  @Tag("order")
  public static class Outer {

    /** Inherits the enclosing class's tags. */
    @Nested
    public class Inner {

      @FixtureCase
      @DisplayName("[FR-61][ADR-0006] consumes no order ID")
      void inheritsEnclosingTags() {}
    }
  }

  /** Abstract base with tags and a test method; checked through its subclass only. */
  @Tag("parity")
  @Tag("signon")
  public abstract static class Base {

    @FixtureCase
    @DisplayName("[FR-22] signs on a demo user")
    void inheritedMethod() {}
  }

  /** Inherits the base class's tags and method. */
  public static class Sub extends Base {}
}
