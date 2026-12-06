package com.example.petstore.cart.internal;

import com.example.petstore.cart.CartService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The cart endpoints of {@code /api/v1} (design-spec §4, ADR-0004) on the same session cart and
 * rules as the screens. Every call answers with the cart. Errors are mapped by the shared REST
 * handler (an unknown item is 404, a quantity above 999 is 400 with {@code fields}).
 */
@RestController
@RequestMapping("/api/v1/cart")
class CartApiController {

  /** Body of {@code POST /cart/items}. */
  record AddItem(@NotBlank(message = "{cart.itemId.required}") String itemId) {}

  /** Body of {@code PATCH /cart/items/{itemId}}. */
  record SetQuantity(
      @NotNull(message = "{cart.quantity.required}")
          @Max(value = Quantity.MAX, message = "{cart.quantity.max}")
          Integer quantity) {}

  private final CartService cart;

  CartApiController(CartService cart) {
    this.cart = cart;
  }

  @GetMapping
  CartBody get() {
    return CartBody.of(cart.view());
  }

  @PostMapping("/items")
  CartBody add(@Valid @RequestBody AddItem body) {
    cart.add(body.itemId());
    return get();
  }

  @PatchMapping("/items/{itemId}")
  CartBody setQuantity(@PathVariable String itemId, @Valid @RequestBody SetQuantity body) {
    cart.setQuantity(itemId, body.quantity());
    return get();
  }

  @DeleteMapping("/items/{itemId}")
  CartBody remove(@PathVariable String itemId) {
    cart.remove(itemId);
    return get();
  }
}
