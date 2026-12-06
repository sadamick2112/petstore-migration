package com.example.petstore.testsupport;

import com.example.petstore.cart.CartService;
import org.mockito.Mockito;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * A mock {@link CartService} for {@code @WebMvcTest} slices that are not about the cart. The cart's
 * controllers are part of every web slice (T-CART). Import it with
 * {@code @Import(CartSliceStubs.class)}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class CartSliceStubs {

  @Bean
  CartService mockCartService() {
    return Mockito.mock(CartService.class);
  }
}
