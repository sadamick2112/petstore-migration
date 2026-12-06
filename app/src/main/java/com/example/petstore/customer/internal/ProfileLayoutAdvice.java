package com.example.petstore.customer.internal;

import com.example.petstore.catalog.CatalogService;
import com.example.petstore.catalog.ProductView;
import com.example.petstore.customer.CustomerService;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.shared.CurrentLocale;
import com.example.petstore.shared.NotFoundException;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Adds {@code myList} and {@code adviceBanner} to the model of every page for a signed-on user
 * whose profile asks for them (design-spec §1, FR-13; legacy {@code mylist.jsp}, {@code
 * advice_banner.jsp}). The layout in {@code shared} only reads the two attributes.
 *
 * <p>Like legacy, the list is the first 10 products of the favourite category, named in the page's
 * locale ({@code mylist.jsp:56-62}, and the {@code ja} and {@code zh} copies of it).
 */
@ControllerAdvice
class ProfileLayoutAdvice {

  private static final int LIST_SIZE = 10;

  /**
   * The layout data of one request.
   *
   * @param myList the products to list, or null when the area is not shown
   * @param adviceBanner the banner image file name, or null when the banner is not shown
   */
  record LayoutProfile(List<ProductView> myList, String adviceBanner) {}

  private static final LayoutProfile NONE = new LayoutProfile(null, null);

  // ObjectProviders keep this advice loadable in web slice tests; nothing is resolved for an
  // anonymous visitor.
  private final ObjectProvider<CustomerService> customers;
  private final ObjectProvider<CatalogService> catalog;
  private final ObjectProvider<CurrentLocale> currentLocale;

  ProfileLayoutAdvice(
      ObjectProvider<CustomerService> customers,
      ObjectProvider<CatalogService> catalog,
      ObjectProvider<CurrentLocale> currentLocale) {
    this.customers = customers;
    this.catalog = catalog;
    this.currentLocale = currentLocale;
  }

  @ModelAttribute
  void addTo(Model model) {
    LayoutProfile profile = profile();
    model.addAttribute("myList", profile.myList());
    model.addAttribute("adviceBanner", profile.adviceBanner());
  }

  LayoutProfile profile() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken) {
      return NONE;
    }
    CustomerService service = customers.getIfAvailable();
    if (service == null) {
      return NONE; // a web slice test without the customer beans
    }
    return service
        .find(authentication.getName())
        .filter(customer -> customer.profile().favoriteCategory() != null)
        .map(this::layoutOf)
        .orElse(NONE);
  }

  private LayoutProfile layoutOf(CustomerView customer) {
    String category = customer.profile().favoriteCategory();
    List<ProductView> list = customer.profile().myList() ? products(category) : null;
    String banner = customer.profile().banner() ? BannerImages.forCategory(category) : null;
    return new LayoutProfile(list, banner);
  }

  /** A category that is not in the catalog shows an empty list, not an error page. */
  private List<ProductView> products(String category) {
    try {
      return catalog
          .getObject()
          .products(category, currentLocale.getObject().get(), 0, LIST_SIZE)
          .items();
    } catch (NotFoundException e) {
      return List.of();
    }
  }
}
