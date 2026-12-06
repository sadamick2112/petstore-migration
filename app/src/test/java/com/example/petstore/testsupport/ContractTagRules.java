package com.example.petstore.testsupport;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.WildcardType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.platform.commons.annotation.Testable;
import org.junit.platform.commons.support.AnnotationSupport;
import org.junit.platform.commons.support.HierarchyTraversalMode;
import org.junit.platform.commons.support.ReflectionSupport;

/**
 * The contract-test tag and display-name rules (ADR-0022 addenda, design-spec §13 "Tags and
 * names").
 *
 * <ul>
 *   <li>Exactly one of {@code parity} or {@code deviation}.
 *   <li>Exactly one slice tag.
 *   <li>Parity: {@code [FR-nn] …}. Deviation: {@code [FR-nn][ADR-nnnn] …}, optionally followed by
 *       {@code [ADR-0004]} for a REST test ({@code [FR-nn][ADR-0004] …} alone is a REST test on a
 *       parity FR).
 *   <li>A test factory (a test method that returns something) returns only {@code DynamicTest}s,
 *       never a {@code DynamicContainer}: with the phrased-name reporter, a container's own name
 *       would lead the JUnit XML name instead of the method's {@code [FR-nn]} display name
 *       (ADR-0022 addendum, T-CT-BASE probe).
 * </ul>
 *
 * Whether the ADR matches the requirement row is checked by {@code scripts/equivalence_matrix.py}.
 */
final class ContractTagRules {

  static final String PARITY = "parity";
  static final String DEVIATION = "deviation";
  static final Set<String> SLICES =
      Set.of("shared", "catalog", "cart", "signon", "customer", "order");
  static final String REST_ADR = "ADR-0004";

  static final String ONE_KIND = "exactly one of the tags parity or deviation";
  static final String ONE_SLICE = "exactly one slice tag of " + new TreeSet<>(SLICES);
  static final String DISPLAY_NAME = "a @DisplayName on the test method";
  static final String PARITY_NAME = "parity display name '[FR-nn] <text>' with no ADR";
  static final String DEVIATION_NAME =
      "deviation display name '[FR-nn][ADR-nnnn] <text>' or '[FR-nn][ADR-nnnn][ADR-0004] <text>'";
  static final String FLAT_FACTORY =
      "a test factory returning only DynamicTest (Stream, Collection, Iterable, Iterator or array"
          + " of DynamicTest), no DynamicContainer";

  private static final Pattern PARITY_PATTERN = Pattern.compile("^\\[FR-\\d{2}] \\S.*");
  private static final Pattern DEVIATION_PATTERN =
      Pattern.compile("^\\[FR-\\d{2}]\\[(ADR-\\d{4})](\\[ADR-0004])? \\S.*");

  /** A broken rule; {@code test} is {@code <class name>#<method name>}. */
  record Violation(String test, String rule) {}

  private ContractTagRules() {}

  static List<Violation> check(Collection<Class<?>> classes) {
    List<Violation> violations = new ArrayList<>();
    for (Class<?> type : classes) {
      if (Modifier.isAbstract(type.getModifiers()) || type.isInterface()) {
        continue;
      }
      for (Method method :
          ReflectionSupport.findMethods(
              type, ContractTagRules::isTest, HierarchyTraversalMode.TOP_DOWN)) {
        String test = type.getName() + "#" + method.getName();
        checkMethod(type, method).forEach(rule -> violations.add(new Violation(test, rule)));
      }
    }
    return violations;
  }

  static boolean isTest(Method method) {
    return AnnotationSupport.isAnnotated(method, Testable.class);
  }

  private static List<String> checkMethod(Class<?> type, Method method) {
    List<String> broken = new ArrayList<>();
    Set<String> tags = tagsOf(type, method);

    List<String> kinds =
        tags.stream().filter(t -> t.equals(PARITY) || t.equals(DEVIATION)).toList();
    if (kinds.size() != 1) {
      broken.add(ONE_KIND);
    }
    if (tags.stream().filter(SLICES::contains).count() != 1) {
      broken.add(ONE_SLICE);
    }

    if (!returnsOnlyDynamicTests(method)) {
      broken.add(FLAT_FACTORY);
    }

    Optional<String> name =
        AnnotationSupport.findAnnotation(method, DisplayName.class).map(DisplayName::value);
    if (name.isEmpty()) {
      broken.add(DISPLAY_NAME);
    } else if (kinds.size() == 1) {
      if (kinds.get(0).equals(PARITY) && !PARITY_PATTERN.matcher(name.get()).matches()) {
        broken.add(PARITY_NAME);
      } else if (kinds.get(0).equals(DEVIATION) && !isDeviationName(name.get())) {
        broken.add(DEVIATION_NAME);
      }
    }
    return broken;
  }

  /** True for a void test, or a factory whose declared elements are {@code DynamicTest}. */
  private static boolean returnsOnlyDynamicTests(Method method) {
    Type type = method.getGenericReturnType();
    if (type == void.class || type == DynamicTest.class) {
      return true;
    }
    if (type instanceof Class<?> array && array.isArray()) {
      return array.getComponentType() == DynamicTest.class;
    }
    if (type instanceof ParameterizedType generic && generic.getActualTypeArguments().length == 1) {
      Type element = generic.getActualTypeArguments()[0];
      if (element instanceof WildcardType wildcard) {
        return wildcard.getUpperBounds().length == 1
            && wildcard.getUpperBounds()[0] == DynamicTest.class;
      }
      return element == DynamicTest.class;
    }
    return false;
  }

  private static boolean isDeviationName(String name) {
    Matcher m = DEVIATION_PATTERN.matcher(name);
    if (!m.matches()) {
      return false;
    }
    boolean rest = m.group(2) != null;
    return !(rest && m.group(1).equals(REST_ADR));
  }

  /**
   * Tags on the method, its class and superclasses, and the classes enclosing a {@code @Nested}.
   */
  private static Set<String> tagsOf(Class<?> type, Method method) {
    Set<String> tags = new TreeSet<>();
    AnnotationSupport.findRepeatableAnnotations(method, Tag.class)
        .forEach(t -> tags.add(t.value()));
    for (Class<?> c = type; c != null; c = enclosingIfNested(c)) {
      AnnotationSupport.findRepeatableAnnotations(c, Tag.class).forEach(t -> tags.add(t.value()));
    }
    return tags;
  }

  private static Class<?> enclosingIfNested(Class<?> type) {
    return AnnotationSupport.isAnnotated(type, Nested.class) ? type.getEnclosingClass() : null;
  }
}
