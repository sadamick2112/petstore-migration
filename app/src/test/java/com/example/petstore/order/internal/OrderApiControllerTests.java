package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.petstore.customer.ContactInfo;
import com.example.petstore.order.CartEmptyException;
import com.example.petstore.order.CheckoutService;
import com.example.petstore.order.PlacedOrder;
import jakarta.validation.Validation;
import java.security.Principal;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;

/** {@code POST /api/v1/orders} (design-spec §4): the same rules as the form. */
class OrderApiControllerTests {

  private static final Principal USER = () -> "j2ee";
  private static final ContactInfo OK =
      new ContactInfo("F", "G", "1 St", "", "City", "Texas", "75001", "USA", "555", "bill@x.y");

  private final CheckoutService checkout = mock(CheckoutService.class);
  private final OrderApiController controller =
      new OrderApiController(
          provider(checkout),
          provider(
              new OrderFormValidator(Validation.buildDefaultValidatorFactory().getValidator())));

  @SuppressWarnings("unchecked")
  private static <T> ObjectProvider<T> provider(T bean) {
    ObjectProvider<T> provider = mock(ObjectProvider.class);
    when(provider.getObject()).thenReturn(bean);
    return provider;
  }

  @Test
  void aValidOrderIs201WithTheIdAndEmail() throws Exception {
    when(checkout.checkout("j2ee", OK, OK)).thenReturn(new PlacedOrder("10011", "bill@x.y"));

    ResponseEntity<PlacedOrder> response = controller.place(new OrderForm(OK, OK), USER);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getBody()).isEqualTo(new PlacedOrder("10011", "bill@x.y"));
  }

  @Test
  void anInvalidBodyIsABindExceptionWithTheFieldKeysAndPlacesNothing() {
    ContactInfo blank =
        new ContactInfo("", "G", "1 St", "", "City", "Texas", "75001", "USA", "555", "");

    assertThatThrownBy(() -> controller.place(new OrderForm(blank, OK), USER))
        .isInstanceOfSatisfying(
            BindException.class,
            e ->
                assertThat(e.getFieldError("billTo.familyName").getDefaultMessage())
                    .isEqualTo("contact.familyName.required"));
    verifyNoInteractions(checkout);
  }

  @Test
  void aMissingBodyPartIsInvalidToo() {
    assertThatThrownBy(() -> controller.place(new OrderForm(null, null), USER))
        .isInstanceOf(BindException.class);
  }

  @Test
  void anEmptyCartIs409WithTheCorrelationId() {
    when(checkout.checkout(any(), any(), any())).thenThrow(new CartEmptyException());
    MDC.put("correlationId", "cid-1");
    try {
      ResponseEntity<?> response = controller.cartEmpty();

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
      assertThat(response.getBody())
          .isEqualTo(new OrderApiController.ConflictBody(409, "Conflict", "cid-1"));
    } finally {
      MDC.remove("correlationId");
    }
  }
}
