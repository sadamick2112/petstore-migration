package com.example.petstore.customer.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.petstore.catalog.CatalogService;
import com.example.petstore.catalog.CategoryView;
import com.example.petstore.catalog.ItemView;
import com.example.petstore.catalog.Page;
import com.example.petstore.catalog.ProductView;
import com.example.petstore.customer.ContactInfo;
import com.example.petstore.customer.CustomerService;
import com.example.petstore.customer.CustomerView;
import com.example.petstore.customer.ProfileView;
import com.example.petstore.shared.CurrentLocale;
import com.example.petstore.shared.NotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

/** The my-list area and the advice banner of the layout (FR-13; mylist.jsp, advice_banner.jsp). */
class ProfileLayoutAdviceTests {

  private final List<String> productCalls = new ArrayList<>();
  private boolean categoryMissing;

  private final CatalogService catalog =
      new CatalogService() {
        @Override
        public Page<CategoryView> categories(Locale locale, int start, int count) {
          throw new UnsupportedOperationException();
        }

        @Override
        public Page<ProductView> products(String categoryId, Locale locale, int start, int count) {
          productCalls.add(categoryId + "/" + locale + "/" + start + "/" + count);
          if (categoryMissing) {
            throw new NotFoundException("category");
          }
          return new Page<>(
              List.of(new ProductView("FI-SW-01", categoryId, "Angelfish", "i.gif", "d")),
              start,
              false);
        }

        @Override
        public Page<ItemView> items(String productId, Locale locale, int start, int count) {
          throw new UnsupportedOperationException();
        }

        @Override
        public ItemView item(String itemId, Locale locale) {
          throw new UnsupportedOperationException();
        }

        @Override
        public Page<ItemView> search(String keywords, Locale locale, int start, int count) {
          throw new UnsupportedOperationException();
        }
      };

  private CustomerView customer(boolean myList, boolean banner, String category) {
    return new CustomerView(
        "u",
        ContactInfo.empty(),
        "",
        "",
        "",
        "",
        new ProfileView("en_US", category, myList, banner));
  }

  private Locale pageLocale = Locale.US;

  private final CurrentLocale currentLocale =
      new CurrentLocale() {
        @Override
        public Locale get() {
          return pageLocale;
        }

        @Override
        public void set(String code) {
          throw new UnsupportedOperationException();
        }
      };

  private ProfileLayoutAdvice advice(CustomerView view) {
    return new ProfileLayoutAdvice(
        Providers.of(
            CustomerService.class, new StubCustomerService(user -> Optional.ofNullable(view))),
        Providers.of(CatalogService.class, catalog),
        Providers.of(CurrentLocale.class, currentLocale));
  }

  private static void signIn(String user) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                user, null, AuthorityUtils.NO_AUTHORITIES));
  }

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void anAnonymousVisitorHasNeitherAndNothingIsQueried() {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new AnonymousAuthenticationToken(
                "k", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
    ProfileLayoutAdvice advice = advice(customer(true, true, "FISH"));

    assertThat(advice.profile().myList()).isNull();
    assertThat(advice.profile().adviceBanner()).isNull();
    assertThat(productCalls).isEmpty();
  }

  @Test
  void noAuthenticationAtAllHasNeither() {
    assertThat(advice(customer(true, true, "FISH")).profile().myList()).isNull();
  }

  @Test
  void myListShowsTheFavouriteCategoryProductsFirstTen() {
    signIn("u");

    List<ProductView> list = advice(customer(true, false, "FISH")).profile().myList();

    assertThat(list).extracting(ProductView::id).containsExactly("FI-SW-01");
    // mylist.jsp:56-62 sets the catalog to start 0, count 10.
    assertThat(productCalls).containsExactly("FISH/en_US/0/10");
  }

  @Test
  void theListIsNamedInThePagesLocale() {
    signIn("u");
    pageLocale = Locale.JAPAN;

    advice(customer(true, false, "FISH")).profile();

    // ja/mylist.jsp:69 sets the catalog locale to ja_JP.
    assertThat(productCalls).containsExactly("FISH/ja_JP/0/10");
  }

  @Test
  void myListOffMeansNoListAndNoQuery() {
    signIn("u");

    assertThat(advice(customer(false, true, "FISH")).profile().myList()).isNull();
    assertThat(productCalls).isEmpty();
  }

  @Test
  void aFavouriteCategoryThatIsNotInTheCatalogShowsAnEmptyList() {
    signIn("u");
    categoryMissing = true;

    assertThat(advice(customer(true, true, "SNAKES")).profile().myList()).isEmpty();
  }

  @Test
  void theBannerFollowsTheFavouriteCategoryAndThePreference() {
    signIn("u");

    assertThat(advice(customer(false, true, "FISH")).profile().adviceBanner())
        .isEqualTo("banner_fish.gif");
    assertThat(advice(customer(true, false, "FISH")).profile().adviceBanner()).isNull();
  }

  @Test
  void aUserWithoutAnAccountHasNeither() {
    signIn("nobody");
    ProfileLayoutAdvice advice = advice(null);

    assertThat(advice.profile().myList()).isNull();
    assertThat(advice.profile().adviceBanner()).isNull();
  }

  @Test
  void noFavouriteCategoryMeansNoListAndNoBanner() {
    signIn("u");
    ProfileLayoutAdvice advice = advice(customer(true, true, null));

    assertThat(advice.profile().myList()).isNull();
    assertThat(advice.profile().adviceBanner()).isNull();
  }
}
