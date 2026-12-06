package com.example.petstore.shared.internal;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Map;

/** The REST {@code Error} schema (design-spec §4): never carries an exception message. */
@JsonInclude(JsonInclude.Include.NON_NULL)
record ErrorBody(int status, String error, String correlationId, Map<String, String> fields) {}
