package com.example.petstore.cart.internal;

import com.example.petstore.cart.CartService;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The cart screens on the legacy URLs (design-spec §2). Actions on {@code cart.do} are POST only
 * (FR-34, ADR-0011): a GET with an {@code action} is answered with 405 explicitly, because a GET
 * mapping restricted by {@code params = "!action"} alone could produce a 400 (design-spec §2).
 */
@Controller
class CartController {

  private static final String VIEW = "cart/cart";
  private static final String REDIRECT = "redirect:/cart.screen";

  private final CartService cart;

  CartController(CartService cart) {
    this.cart = cart;
  }

  @GetMapping(path = "/cart.screen")
  String screen(Model model) {
    return show(model, false);
  }

  @GetMapping(path = "/cart.do", params = "!action")
  String show(Model model) {
    return show(model, false);
  }

  @GetMapping(path = "/cart.do", params = "action")
  String actionByGet() throws HttpRequestMethodNotSupportedException {
    throw new HttpRequestMethodNotSupportedException("GET", List.of("POST"));
  }

  /**
   * purchase, remove or update (legacy {@code CartHTMLAction}); a missing or unknown action does
   * nothing and shows the cart.
   */
  @PostMapping("/cart.do")
  String act(
      @RequestParam(name = "action", required = false) String action,
      @RequestParam(name = "itemId", required = false) String itemId,
      @RequestParam Map<String, String> params,
      Model model) {
    if ("purchase".equals(action) && itemId != null) {
      cart.add(itemId);
    } else if ("remove".equals(action) && itemId != null) {
      cart.remove(itemId);
    } else if ("update".equals(action)) {
      QuantityUpdate update = QuantityUpdate.from(params);
      update.accepted().forEach(cart::setQuantity);
      if (!update.tooLarge().isEmpty()) {
        return show(model, true);
      }
    }
    return REDIRECT;
  }

  private String show(Model model, boolean quantityTooLarge) {
    model.addAttribute("cart", cart.view());
    model.addAttribute("quantityTooLarge", quantityTooLarge);
    return VIEW;
  }
}
