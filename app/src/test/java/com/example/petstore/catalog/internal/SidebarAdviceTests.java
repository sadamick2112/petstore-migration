package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.petstore.catalog.CatalogService;
import com.example.petstore.catalog.CategoryView;
import com.example.petstore.catalog.Page;
import com.example.petstore.shared.CurrentLocale;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/** The {@code sidebarCategories} model attribute (design-spec §1, §10, FR-02). */
class SidebarAdviceTests {

  private final CatalogService catalog = mock(CatalogService.class);
  private final CurrentLocale locale = mock(CurrentLocale.class);
  private final SidebarAdvice advice = new SidebarAdvice(catalog, locale);

  private static MockHttpServletRequest request(String path) {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/petstore" + path);
    request.setContextPath("/petstore");
    return request;
  }

  @Test
  void listsFiveCategoriesOfTheCurrentLocale() {
    List<CategoryView> categories = List.of(new CategoryView("BIRDS", "Birds", "b.gif", null));
    when(locale.get()).thenReturn(Locale.JAPAN);
    when(catalog.categories(Locale.JAPAN, 0, 5)).thenReturn(new Page<>(categories, 0, false));

    assertThat(advice.sidebarCategories(request("/main.screen"))).isEqualTo(categories);
  }

  @Test
  void keepsTheListOnTheRequestSoAnErrorPageStillShowsTheSidebar() {
    List<CategoryView> categories = List.of(new CategoryView("BIRDS", "Birds", "b.gif", null));
    when(locale.get()).thenReturn(Locale.US);
    when(catalog.categories(Locale.US, 0, 5)).thenReturn(new Page<>(categories, 0, false));
    MockHttpServletRequest request = request("/item.screen");

    advice.sidebarCategories(request);

    assertThat(request.getAttribute("sidebarCategories")).isEqualTo(categories);
  }

  @Test
  void doesNothingForTheRestApi() {
    assertThat(advice.sidebarCategories(request("/api/v1/categories"))).isNull();
    verifyNoInteractions(catalog);
  }

  @Test
  void aCatalogFailureIsNotHidden() {
    when(locale.get()).thenReturn(Locale.US);
    when(catalog.categories(Locale.US, 0, 5)).thenThrow(new IllegalStateException("db down"));

    assertThatThrownBy(() -> advice.sidebarCategories(request("/main.screen")))
        .isInstanceOf(IllegalStateException.class);
  }
}
