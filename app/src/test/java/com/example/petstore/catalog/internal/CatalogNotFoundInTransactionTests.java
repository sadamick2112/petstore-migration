package com.example.petstore.catalog.internal;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.petstore.catalog.CatalogService;
import com.example.petstore.shared.NotFoundException;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * T-ORDER: the cart handles a {@link NotFoundException} from the catalog (an item with no row in
 * the locale, ADR-0020 addendum). Checkout reads the cart inside its transaction, so that handled
 * exception must not mark the caller's transaction rollback-only (FR-56).
 */
@SpringBootTest
@ActiveProfiles("test")
class CatalogNotFoundInTransactionTests {

  private final CatalogService catalog;
  private final TransactionTemplate transaction;

  CatalogNotFoundInTransactionTests(CatalogService catalog, TransactionTemplate transaction) {
    this.catalog = catalog;
    this.transaction = transaction;
  }

  @Test
  void aHandledNotFoundDoesNotRollTheCallersTransactionBack() {
    assertThatCode(() ->
            transaction.executeWithoutResult(status -> {
              assertThatThrownBy(() -> catalog.item("EST-15", Locale.JAPAN))
                  .isInstanceOf(NotFoundException.class);
            }))
        .doesNotThrowAnyException();
  }
}
