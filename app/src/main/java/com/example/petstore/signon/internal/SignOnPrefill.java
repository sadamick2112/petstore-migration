package com.example.petstore.signon.internal;

import org.springframework.core.env.Environment;

/**
 * What the sign-on form is pre-filled with (signon.jsp:65-109, FR-29, FR-31). A {@code bp_signon}
 * user name always wins and never comes with a password. Without the cookie, the demo account is
 * used only when {@code petstore.demo-prefill} is on (ADR-0026), which is off by default and in
 * {@code prod} (NFR-30). The demo values come from configuration and are never in a template.
 *
 * @param enabled the value of {@code petstore.demo-prefill}
 * @param demoUsername the demo user name from configuration, or empty
 * @param demoPassword the demo password from configuration, or empty; never in {@code toString}
 */
record SignOnPrefill(boolean enabled, String demoUsername, String demoPassword) {

  static SignOnPrefill from(Environment env) {
    return new SignOnPrefill(
        env.getProperty("petstore.demo-prefill", Boolean.class, false),
        env.getProperty("petstore.demo.username", ""),
        env.getProperty("petstore.demo.password", ""));
  }

  /** The user name field; {@code rememberedUser} is the decoded cookie value or null. */
  String username(String rememberedUser) {
    if (rememberedUser != null) {
      return rememberedUser;
    }
    return enabled ? demoUsername : "";
  }

  String password(String rememberedUser) {
    return rememberedUser == null && enabled ? demoPassword : "";
  }

  /** The "remember my user name" box is ticked when the cookie exists. */
  boolean rememberChecked(String rememberedUser) {
    return rememberedUser != null;
  }

  @Override
  public String toString() {
    return "SignOnPrefill[enabled="
        + enabled
        + ", demoUsername="
        + demoUsername
        + ", demoPassword=****]";
  }
}
