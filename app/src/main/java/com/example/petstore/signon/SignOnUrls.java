package com.example.petstore.signon;

/**
 * The sign-on paths other modules refer to (design-spec §2, §9). Paths are relative to the context.
 */
public final class SignOnUrls {

  /** The sign-on form; also the target of the server-side forward for protected pages. */
  public static final String SIGNON_SCREEN = "/signon.screen";

  /** Where a successful sign-on or sign-up goes when no page was requested first (FR-28). */
  public static final String DEFAULT_TARGET = "/main.screen";

  /** The step-2 form that follows {@code createuser.do}. */
  public static final String CREATE_CUSTOMER_SCREEN = "/create_customer.screen";

  /**
   * The view of step 2, rendered by {@code createuser.do} itself. It lives in the customer module's
   * templates; only its name is known here.
   */
  public static final String CREATE_CUSTOMER_VIEW = "customer/create_customer";

  private SignOnUrls() {}
}
