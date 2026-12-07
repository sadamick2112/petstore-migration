package com.example.petstore.catalog.internal;

import static com.example.petstore.catalog.internal.CatalogDocuments.CATEGORIES;
import static com.example.petstore.catalog.internal.CatalogDocuments.ITEMS;
import static com.example.petstore.catalog.internal.CatalogDocuments.PRODUCTS;
import static com.example.petstore.catalog.internal.CatalogDocuments.detailsPath;
import static org.springframework.data.mongodb.core.query.Criteria.where;

import com.example.petstore.catalog.CategoryView;
import com.example.petstore.catalog.ProductView;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/**
 * The catalog on MongoDB (branch {@code spike/mongodb}; ADR-0024 addendum 2026-12-06, design-spec
 * §14): the same {@link CatalogRepository} contract as the JPA queries, over the {@code
 * categories}, {@code products} and {@code items} collections. A locale is "present" when {@code
 * details.<locale>} exists; an item needs its product in the locale too, as the SQL join does.
 * Lists sort as the SQL does (name then ID, or item ID) and page with {@code skip}/{@code limit}.
 */
@Repository
@Primary
@Profile("mongo")
class MongoCatalogRepository implements CatalogRepository {

  private static final String PRODUCT = "product";
  private static final String REGEX_OPTIONS = "is";

  private final MongoTemplate mongo;

  MongoCatalogRepository(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  private static Criteria inLocale(String locale) {
    return where(detailsPath(locale)).exists(true);
  }

  private static Query paged(Query query, Pageable page, Sort sort) {
    return query.with(sort).skip(page.getOffset()).limit(page.getPageSize());
  }

  private static Sort byNameThenId(String locale) {
    return Sort.by(detailsPath(locale) + ".name", "_id");
  }

  @Override
  public List<CategoryView> categories(String locale, Pageable page) {
    Query query = paged(new Query(inLocale(locale)), page, byNameThenId(locale));
    return mongo.find(query, Document.class, CATEGORIES).stream()
        .map(c -> CatalogDocuments.category(c, locale))
        .toList();
  }

  @Override
  public boolean categoryExists(String categoryId, String locale) {
    return mongo.exists(
        new Query(where("_id").is(categoryId).andOperator(inLocale(locale))), CATEGORIES);
  }

  @Override
  public List<ProductView> products(String categoryId, String locale, Pageable page) {
    Query query =
        paged(
            new Query(where("categoryId").is(categoryId).andOperator(inLocale(locale))),
            page,
            byNameThenId(locale));
    return mongo.find(query, Document.class, PRODUCTS).stream()
        .map(p -> CatalogDocuments.product(p, locale))
        .toList();
  }

  @Override
  public boolean productExists(String productId, String locale) {
    return productInLocale(productId, locale).isPresent();
  }

  private Optional<Document> productInLocale(String productId, String locale) {
    return Optional.ofNullable(
        mongo.findOne(
            new Query(where("_id").is(productId).andOperator(inLocale(locale))),
            Document.class,
            PRODUCTS));
  }

  @Override
  public List<ItemRow> items(String productId, String locale, Pageable page) {
    Optional<Document> product = productInLocale(productId, locale);
    if (product.isEmpty()) {
      return List.of();
    }
    String productName = CatalogDocuments.productName(product.get(), locale);
    Query query =
        paged(
            new Query(where("productId").is(productId).andOperator(inLocale(locale))),
            page,
            Sort.by("_id"));
    return mongo.find(query, Document.class, ITEMS).stream()
        .map(i -> CatalogDocuments.item(i, productName, locale))
        .toList();
  }

  @Override
  public Optional<ItemRow> item(String itemId, String locale) {
    Document item =
        mongo.findOne(
            new Query(where("_id").is(itemId).andOperator(inLocale(locale))),
            Document.class,
            ITEMS);
    if (item == null) {
      return Optional.empty();
    }
    return productInLocale(item.getString("productId"), locale)
        .map(p -> CatalogDocuments.item(item, CatalogDocuments.productName(p, locale), locale));
  }

  /**
   * Legacy {@code SEARCH_ITEMS}: items of the locale whose product name, category ID or item
   * description contains ANY keyword (SQL {@code LIKE}, case-insensitive), ordered by item ID. The
   * product name needs a {@code $lookup}; every keyword becomes a quoted regex, never raw input. No
   * keywords match nothing, as the empty SQL {@code OR} does ({@code $or} needs one entry).
   */
  @Override
  public List<ItemRow> search(List<String> keywords, String locale, Pageable page) {
    if (keywords.isEmpty()) {
      return List.of();
    }
    String details = detailsPath(locale);
    String productDetails = PRODUCT + "." + details;
    List<Criteria> matchesAny = new ArrayList<>();
    for (String keyword : keywords) {
      String regex = CatalogDocuments.likeToRegex(keyword);
      matchesAny.add(where(productDetails + ".name").regex(regex, REGEX_OPTIONS));
      matchesAny.add(where("categoryId").regex(regex, REGEX_OPTIONS));
      matchesAny.add(where(details + ".descn").regex(regex, REGEX_OPTIONS));
    }
    Aggregation aggregation =
        Aggregation.newAggregation(
            Aggregation.match(inLocale(locale)),
            Aggregation.lookup(PRODUCTS, "productId", "_id", PRODUCT),
            Aggregation.unwind(PRODUCT),
            Aggregation.match(where(productDetails).exists(true)),
            Aggregation.match(new Criteria().orOperator(matchesAny)),
            Aggregation.sort(Sort.by("_id")),
            Aggregation.skip(page.getOffset()),
            Aggregation.limit(page.getPageSize()));
    return mongo.aggregate(aggregation, ITEMS, Document.class).getMappedResults().stream()
        .map(i ->
            CatalogDocuments.item(
                i, CatalogDocuments.productName(i.get(PRODUCT, Document.class), locale), locale))
        .toList();
  }
}
