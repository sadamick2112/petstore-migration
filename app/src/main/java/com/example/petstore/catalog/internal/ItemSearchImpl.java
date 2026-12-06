package com.example.petstore.catalog.internal;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Pageable;

/**
 * Legacy {@code SEARCH_ITEMS} ({@code CatalogDAOSQL.xml:112-127}): the item, item details, product
 * and product details joined in one locale, then {@code (lower(name) like ? or lower(catid) like ?
 * or lower(descn) like ?)} for each keyword, OR-ed. Every value is bound, never concatenated.
 */
class ItemSearchImpl implements ItemSearch {

  private final EntityManager entityManager;

  ItemSearchImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public List<ItemRow> search(List<String> keywords, String locale, Pageable page) {
    CriteriaBuilder cb = entityManager.getCriteriaBuilder();
    CriteriaQuery<ItemRow> query = cb.createQuery(ItemRow.class);
    Root<ItemEntity> item = query.from(ItemEntity.class);
    Root<ItemDetailsEntity> details = query.from(ItemDetailsEntity.class);
    Root<ProductEntity> product = query.from(ProductEntity.class);
    Root<ProductDetailsEntity> productDetails = query.from(ProductDetailsEntity.class);

    List<Predicate> matchesAny = new ArrayList<>();
    for (String keyword : keywords) {
      String pattern = "%" + keyword + "%";
      matchesAny.add(cb.like(cb.lower(productDetails.<String>get("name")), pattern));
      matchesAny.add(cb.like(cb.lower(product.<String>get("categoryId")), pattern));
      matchesAny.add(cb.like(cb.lower(details.<String>get("description")), pattern));
    }
    query
        .select(
            cb.construct(
                ItemRow.class,
                item.get("id"),
                item.get("productId"),
                product.get("categoryId"),
                productDetails.get("name"),
                details.get("description"),
                details.get("image"),
                details.get("attr1"),
                details.get("attr2"),
                details.get("attr3"),
                details.get("attr4"),
                details.get("attr5"),
                details.get("listPrice"),
                details.get("unitCost")))
        .where(
            cb.equal(details.get("id"), item.get("id")),
            cb.equal(product.get("id"), item.get("productId")),
            cb.equal(productDetails.get("id"), product.get("id")),
            cb.equal(productDetails.get("locale"), details.get("locale")),
            cb.equal(details.get("locale"), locale),
            cb.or(matchesAny.toArray(Predicate[]::new)))
        .orderBy(cb.asc(item.get("id")));
    return entityManager
        .createQuery(query)
        .setFirstResult((int) page.getOffset())
        .setMaxResults(page.getPageSize())
        .getResultList();
  }
}
