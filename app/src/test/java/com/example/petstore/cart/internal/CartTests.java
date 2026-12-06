package com.example.petstore.cart.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CartTests {

  @Test
  void addPutsQuantityOne() {
    Cart cart = new Cart();
    cart.add("EST-1");
    assertThat(cart.quantities()).containsExactly(Map.entry("EST-1", 1));
  }

  @Test
  void addingAgainResetsQuantityButKeepsPosition() {
    Cart cart = new Cart();
    cart.add("EST-4");
    cart.add("EST-1");
    cart.set("EST-4", 5);
    cart.add("EST-4");
    assertThat(cart.quantities()).containsExactly(Map.entry("EST-4", 1), Map.entry("EST-1", 1));
  }

  @Test
  void setChangesAnExistingLine() {
    Cart cart = new Cart();
    cart.add("EST-1");
    cart.set("EST-1", 999);
    assertThat(cart.quantities()).containsEntry("EST-1", 999);
  }

  @Test
  void zeroOrNegativeRemovesTheLine() {
    Cart cart = new Cart();
    cart.add("EST-1");
    cart.add("EST-4");
    cart.set("EST-1", 0);
    cart.set("EST-4", -3);
    assertThat(cart.quantities()).isEmpty();
  }

  @Test
  void setIgnoresAnItemThatIsNotInTheCart() {
    Cart cart = new Cart();
    cart.set("EST-1", 4);
    assertThat(cart.quantities()).isEmpty();
  }

  @Test
  void setRejectsAboveTheCap() {
    Cart cart = new Cart();
    cart.add("EST-1");
    assertThatIllegalArgumentException().isThrownBy(() -> cart.set("EST-1", 1000));
    assertThat(cart.quantities()).containsEntry("EST-1", 1);
  }

  @Test
  void removeAndClear() {
    Cart cart = new Cart();
    cart.add("EST-1");
    cart.add("EST-4");
    cart.remove("EST-1");
    assertThat(cart.quantities()).containsOnlyKeys("EST-4");
    cart.clear();
    assertThat(cart.quantities()).isEmpty();
  }

  @Test
  void quantitiesIsACopy() {
    Cart cart = new Cart();
    cart.add("EST-1");
    cart.quantities().clear();
    assertThat(cart.quantities()).hasSize(1);
  }

  @Test
  void survivesJavaSerializationInOrder() throws Exception {
    // NFR-20: the session cart can be serialized with the session.
    Cart cart = new Cart();
    cart.add("EST-4");
    cart.add("EST-1");
    cart.set("EST-1", 7);

    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
      out.writeObject(cart);
    }
    Cart copy;
    try (ObjectInputStream in =
        new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
      copy = (Cart) in.readObject();
    }

    assertThat(copy.quantities()).containsExactly(Map.entry("EST-4", 1), Map.entry("EST-1", 7));
  }
}
