package com.example.petstore.signon;

/** Stores a new sign-on user inside the sign-up transaction (FR-41). Implemented in T-SIGNON. */
public interface UserRegistration {

  void register(String username, String passwordHash);
}
