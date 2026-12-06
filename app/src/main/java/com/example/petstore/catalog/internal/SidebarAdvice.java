package com.example.petstore.catalog.internal;

import com.example.petstore.catalog.CatalogService;
import com.example.petstore.catalog.CategoryView;
import com.example.petstore.shared.CurrentLocale;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Adds {@code sidebarCategories} to the model of every HTML controller (design-spec §1): the five
 * categories of the current locale, ordered by name (FR-02). A catalog failure is not hidden.
 *
 * <p>The list is also kept as a request attribute. The shared error handlers build their own model,
 * and Thymeleaf reads request attributes too, so the localized 404 page after a controller has run
 * still shows the sidebar (design-spec §10).
 */
@ControllerAdvice
class SidebarAdvice {

  static final String ATTRIBUTE = "sidebarCategories";
  static final int SIDEBAR_COUNT = 5;
  private static final String API_PREFIX = "/api/";

  private final CatalogService catalog;
  private final CurrentLocale locale;

  SidebarAdvice(CatalogService catalog, CurrentLocale locale) {
    this.catalog = catalog;
    this.locale = locale;
  }

  @ModelAttribute(ATTRIBUTE)
  List<CategoryView> sidebarCategories(HttpServletRequest request) {
    String path = request.getRequestURI().substring(request.getContextPath().length());
    if (path.startsWith(API_PREFIX)) {
      return null;
    }
    List<CategoryView> categories = catalog.categories(locale.get(), 0, SIDEBAR_COUNT).items();
    request.setAttribute(ATTRIBUTE, categories);
    return categories;
  }
}
