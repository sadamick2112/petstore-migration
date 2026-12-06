package com.example.petstore.signon;

/**
 * Published, in the same request, after a user has been authenticated, by sign-on and by sign-up
 * (design-spec §5). {@code customer} handles it synchronously to set the session locale from the
 * profile (FR-18). It is not stored.
 *
 * @param username the signed-on user
 */
public record SignedOn(String username) {}
