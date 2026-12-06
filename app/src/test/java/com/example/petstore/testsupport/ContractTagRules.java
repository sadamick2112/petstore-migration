package com.example.petstore.testsupport;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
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
