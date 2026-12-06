package com.example.petstore.catalog.internal;

import com.example.petstore.catalog.CategoryView;
import com.example.petstore.catalog.ProductView;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Read access to the catalog tables, owned by the {@code catalog} module so that the relational to
 * MongoDB swap stays inside it (CLAUDE.md, design-spec §14). Locale arguments are {@code
 * Locale.toString()} values such as {@code en_US}. Legacy SQL: {@code CatalogDAOSQL.xml:63-111}.
 */
interface CatalogRepository extends Repository<CategoryDetailsEntity, DetailKey>, ItemSearch {

  @Query(
      """
      select new com.example.petstore.catalog.CategoryView(d.id, d.name, d.image, d.description)
      from CategoryDetailsEntity d
      where d.locale = :locale
      order by d.name, d.id
      """)
  List<CategoryView> categories(@Param("locale") String locale, Pageable page);

  @Query(
      """
      select count(d) > 0 from CategoryDetailsEntity d
      where d.id = :categoryId and d.locale = :locale
      """)
  boolean categoryExists(@Param("categoryId") String categoryId, @Param("locale") String locale);

  @Query(
      """
      select new com.example.petstore.catalog.ProductView(
          p.id, p.categoryId, d.name, d.image, d.description)
      from ProductEntity p
      join ProductDetailsEntity d on d.id = p.id
      where p.categoryId = :categoryId and d.locale = :locale
      order by d.name, p.id
      """)
  List<ProductView> products(
      @Param("categoryId") String categoryId, @Param("locale") String locale, Pageable page);

  @Query(
      """
      select count(d) > 0 from ProductDetailsEntity d
      where d.id = :productId and d.locale = :locale
      """)
  boolean productExists(@Param("productId") String productId, @Param("locale") String locale);

  /** Items of a product. Legacy had no ORDER BY; the item ID makes paging repeatable. */
  @Query(
      """
      select new com.example.petstore.catalog.internal.ItemRow(
          i.id, i.productId, p.categoryId, pd.name, d.description, d.image,
          d.attr1, d.attr2, d.attr3, d.attr4, d.attr5, d.listPrice, d.unitCost)
      from ItemEntity i
      join ItemDetailsEntity d on d.id = i.id
      join ProductEntity p on p.id = i.productId
      join ProductDetailsEntity pd on pd.id = p.id and pd.locale = d.locale
      where d.locale = :locale and i.productId = :productId
      order by i.id
      """)
  List<ItemRow> items(
      @Param("productId") String productId, @Param("locale") String locale, Pageable page);

  @Query(
      """
      select new com.example.petstore.catalog.internal.ItemRow(
          i.id, i.productId, p.categoryId, pd.name, d.description, d.image,
          d.attr1, d.attr2, d.attr3, d.attr4, d.attr5, d.listPrice, d.unitCost)
      from ItemEntity i
      join ItemDetailsEntity d on d.id = i.id
      join ProductEntity p on p.id = i.productId
      join ProductDetailsEntity pd on pd.id = p.id and pd.locale = d.locale
      where d.locale = :locale and i.id = :itemId
      """)
  Optional<ItemRow> item(@Param("itemId") String itemId, @Param("locale") String locale);
}
