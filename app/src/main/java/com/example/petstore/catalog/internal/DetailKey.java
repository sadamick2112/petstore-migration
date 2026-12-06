package com.example.petstore.catalog.internal;

import java.io.Serializable;

/** The composite primary key (ID, locale) of the three {@code *_details} tables. */
record DetailKey(String id, String locale) implements Serializable {}
