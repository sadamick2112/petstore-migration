package com.example.petstore.order.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.petstore.customer.ContactInfo;
import com.example.petstore.customer.CustomerService;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.customer.ProfileView;
import com.example.petstore.order.CartEmptyException;
import com.example.petstore.order.CheckoutService;
import com.example.petstore.order.PlacedOrder;
import com.example.petstore.shared.NotFoundException;
import jakarta.validation.Validation;
import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;

/** The order screens (design-spec §2, §3) without a web server. */
class OrderControllerTests {

  private static final Principal USER = () -> "j2ee";
  private static final ContactInfo ACCOUNT =
      new ContactInfo("F", "G", "1 St", "", "City", "Texas", "75001", "USA", "555", "a@b.c");

  private final CheckoutService checkout = mock(CheckoutService.class);
  private final CustomerService customers = mock(CustomerService.class);
  private final OrderController controller =
      new OrderController(
          provider(checkout),
          provider(customers),
          provider(
              new OrderFormValidator(Validation.buildDefaultValidatorFactory().getValidator())));

  @SuppressWarnings("unchecked")
  private static <T> ObjectProvider<T> provider(T bean) {
    ObjectProvider<T> provider = mock(ObjectProvider.class);
    when(provider.getObject()).thenReturn(bean);
    return provider;
  }

  private static Map<String, String> completeForm() {
    Map<String, String> p = new HashMap<>();
    for (String s : new String[] {"_a", "_b"}) {
      p.put("family_name" + s, "F");
      p.put("given_name" + s, "G");
      p.put("address_1" + s, "1 St");
      p.put("city" + s, "City");
      p.put("state_or_province" + s, "Texas");
      p.put("postal_code" + s, "75001");
      p.put("telephone_number" + s, "555");
    }
    p.put("email_a", "bill@x.y");
    return p;
  }

  private CustomerView account() {
    return new CustomerView(
        "j2ee",
        ACCOUNT,
        "****6789",
        "Meow Card",
        "04",
        "04",
        new ProfileView("en_US", "FISH", true, false));
  }

  @Test
  void theFormIsPrefilledFromTheAccount() {
    when(customers.find("j2ee")).thenReturn(Optional.of(account()));
    Model model = new ExtendedModelMap();

    String view = controller.form(USER, model);

    assertThat(view).isEqualTo("order/enter_order_information");
    OrderForm form = (OrderForm) model.getAttribute("form");
    assertThat(form.billTo()).isEqualTo(ACCOUNT);
    assertThat(form.shipTo()).isEqualTo(ACCOUNT);
    assertThat((Iterable<?>) model.getAttribute("errorKeys")).isEmpty();
  }

  @Test
  void aSignedOnUserWithoutAnAccountIsNotFound() {
    when(customers.find("j2ee")).thenReturn(Optional.empty());

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> controller.form(USER, new ExtendedModelMap()))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  void aValidOrderIsPlacedForThePrincipalAndShowsTheConfirmation() {
    when(checkout.checkout(any(), any(), any())).thenReturn(new PlacedOrder("10011", "bill@x.y"));
    Model model = new ExtendedModelMap();

    String view = controller.place(completeForm()::get, USER, model);

    assertThat(view).isEqualTo("order/order_complete");
    assertThat(model.getAttribute("orderId")).isEqualTo("10011");
    assertThat(model.getAttribute("email")).isEqualTo("bill@x.y");
    verify(checkout).checkout(any(), any(), any());
  }

  @Test
  void anInvalidFormIsShownAgainWithItsValuesAndPlacesNothing() {
    Map<String, String> p = completeForm();
    p.put("city_b", "");
    Model model = new ExtendedModelMap();

    String view = controller.place(p::get, USER, model);

    assertThat(view).isEqualTo("order/enter_order_information");
    assertThat(model.getAttribute("errorKeys")).isEqualTo(List.of("contact.city.required"));
    assertThat(((OrderForm) model.getAttribute("form")).billTo().familyName()).isEqualTo("F");
    verifyNoInteractions(checkout);
  }

  @Test
  void anEmptyCartShowsTheCartEmptyErrorPage() {
    when(checkout.checkout(any(), any(), any())).thenThrow(new CartEmptyException());

    String view = controller.place(completeForm()::get, USER, new ExtendedModelMap());

    assertThat(view).isEqualTo("order/cart_empty_order_error");
  }

  @Test
  void theEmptyErrorScreenCanBeOpenedDirectly() {
    assertThat(controller.emptyError()).isEqualTo("order/cart_empty_order_error");
    verify(checkout, never()).checkout(any(), any(), any());
  }
}
