package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.domain.ProductRegistration.SaleStatus;
import com.teamon5.livepick.product.domain.models.ProductEntity;
import com.teamon5.livepick.product.domain.models.ProductListReadEntity;
import com.teamon5.livepick.product.infrastructure.ProductRepository;
import com.teamon5.livepick.product.infrastructure.ProductRepository.ListItem;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductCatalog {

  private final ProductRepository products;
  private final ProductContentsStore contents;

  public ProductCatalog(ProductRepository products, ProductContentsStore contents) {
    this.products = products;
    this.contents = contents;
  }

  public Page listPublic(Query query) {
    return list(null, true, query);
  }

  public Detail getPublic(UUID productUuid) {
    ProductEntity product =
        products.findByProductUuidAndDeletedAtIsNullAndDisplayedTrueAndProductStatusNot(
            productUuid, SaleStatus.DRAFT.name()).orElseThrow(ProductNotFound::new);
    return detail(product);
  }

  Detail detail(ProductEntity product) {
    return Detail.from(product, contents.get(product.getProductId()));
  }

  Page listSeller(UUID shopUuid, Query query) {
    return list(shopUuid, false, query);
  }

  private Page list(UUID shopUuid, boolean publicOnly, Query query) {
    var pageable = PageRequest.of(query.page(), query.size());
    var result = products.findBy(filters(shopUuid, publicOnly, query),
        rows -> rows.as(ListItem.class).page(pageable));
    var allContents = contents.getAll(result.getContent().stream().map(ListItem::getProductId).toList());
    return new Page(result.getContent().stream()
        .map(item -> Summary.from(item, allContents.get(item.getProductId()))).toList(),
        result.getNumber(), result.getSize(), result.getTotalElements());
  }

  private static Specification<ProductEntity> filters(UUID shopUuid, boolean publicOnly,
      Query query) {
    return (root, criteria, builder) -> {
      List<Predicate> filters = new ArrayList<>();
      filters.add(builder.isNull(root.get("deletedAt")));
      if (publicOnly) {
        filters.add(builder.isTrue(root.get("displayed")));
        filters.add(builder.notEqual(root.get("productStatus"), SaleStatus.DRAFT.name()));
      }
      if (shopUuid != null) {
        filters.add(builder.equal(root.get("shopUuid"), shopUuid));
      }
      if (query.keyword() != null && !query.keyword().isBlank()) {
        String keyword = query.keyword().strip().replace("!", "!!")
            .replace("%", "!%").replace("_", "!_");
        filters.add(builder.like(root.get("productName"), "%" + keyword + "%", '!'));
      }
      if (query.category() != null) {
        filters.add(builder.equal(root.get("categoryId"), query.category()));
      }
      if (query.status() != null) {
        filters.add(builder.equal(root.get("productStatus"), query.status().name()));
      }
      if (query.minPrice() != null) {
        filters.add(builder.ge(listPrice(root, criteria, builder, "maxPrice"), query.minPrice()));
      }
      if (query.maxPrice() != null) {
        filters.add(builder.le(listPrice(root, criteria, builder, "minPrice"), query.maxPrice()));
      }
      if (criteria.getResultType() != Long.class) {
        var order = switch (query.sort()) {
          case NEWEST -> builder.desc(root.get("createdAt"));
          case PRICE_ASC -> builder.asc(listPrice(root, criteria, builder, "minPrice"));
          case PRICE_DESC -> builder.desc(listPrice(root, criteria, builder, "minPrice"));
          case NAME_ASC -> builder.asc(root.get("productName"));
        };
        criteria.orderBy(order, builder.desc(root.get("productId")));
      }
      return builder.and(filters.toArray(Predicate[]::new));
    };
  }

  private static Expression<Long> listPrice(Root<ProductEntity> product, CriteriaQuery<?> query,
      CriteriaBuilder builder, String priceField) {
    var price = query.subquery(Long.class);
    var listing = price.from(ProductListReadEntity.class);
    price.select(listing.get(priceField))
        .where(builder.equal(listing.get("productId"), product.get("productId")));
    return builder.coalesce(price, product.get("effectivePrice"));
  }

  public enum Sort {
    NEWEST, PRICE_ASC, PRICE_DESC, NAME_ASC
  }

  public record Query(int page, int size, String keyword, UUID category,
                      SaleStatus status, Long minPrice, Long maxPrice, Sort sort) {}

  public record Summary(UUID productUuid, UUID shopUuid, UUID categoryUuid, String productName,
                        long regularPrice, Long salePrice, String saleStatus, boolean displayed,
                        UUID sellerId, ProductContents contents) {

    static Summary from(ListItem item, ProductContents contents) {
      return new Summary(item.getProductUuid(), item.getShopUuid(), item.getCategoryId(),
          item.getProductName(), item.getRegularPrice(), item.getSalePrice(),
          item.getProductStatus(), item.isDisplayed(), item.getSellerUuid(), contents);
    }

    static Summary from(ProductEntity product, ProductContents contents) {
      return new Summary(product.getProductUuid(), product.getShopUuid(), product.getCategoryId(),
          product.getProductName(), product.getRegularPrice(), product.getSalePrice(),
          product.getProductStatus(), product.isDisplayed(), product.getSellerUuid(), contents);
    }
  }

  public record Detail(Summary product, String productDescription, String detailContent) {

    static Detail from(ProductEntity product, ProductContents contents) {
      return new Detail(Summary.from(product, contents), product.getProductDescription(),
          product.getDetailContent());
    }
  }

  public record Page(List<Summary> content, int page, int size, long totalElements) {}

  public static final class ProductNotFound extends RuntimeException {}
}
