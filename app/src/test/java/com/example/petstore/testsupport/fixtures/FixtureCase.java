package com.example.petstore.testsupport.fixtures;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.platform.commons.annotation.Testable;

/**
 * Marks a fixture method as a test for {@code ContractTagRules}, like {@code @Test} does (both are
 * meta-annotated with {@link Testable}), but the Jupiter engine never runs it.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Testable
public @interface FixtureCase {}
