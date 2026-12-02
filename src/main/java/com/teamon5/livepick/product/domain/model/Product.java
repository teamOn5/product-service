package com.teamon5.livepick.product.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 상품. 상품 등록 화면에서 입력받는 기본 정보를 담는다.
 *
 * <p>1단계: 상품명, 카테고리, 관리코드, 정상가, 할인가만 다룬다. 썸네일·옵션·쇼핑몰 연결은 다음 단계에서 붙인다.
 */
@Entity
@Table(name = "product")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product {
  public static final int MAX_NAME_LENGTH = 50;
  public static final int MAX_MANAGEMENT_CODE_LENGTH = 50;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "product_id")
  private Long id;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "product_uuid", length = 36, nullable = false, updatable = false, unique = true)
  private UUID productUuid;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "owner_seller_uuid", length = 36, nullable = false, updatable = false)
  private UUID ownerSellerId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "category_id", length = 36, nullable = false)
  private UUID categoryId;

  @Column(name = "product_name", length = MAX_NAME_LENGTH, nullable = false)
  private String productName;

  @Column(name = "management_code", length = MAX_MANAGEMENT_CODE_LENGTH)
  private String managementCode;

  @Column(name = "regular_price", nullable = false)
  private long regularPrice;

  @Column(name = "sale_price")
  private Long salePrice;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  private Product(
      UUID ownerSellerId,
      UUID categoryId,
      String productName,
      String managementCode,
      long regularPrice,
      Long salePrice,
      Instant now) {
    this.productUuid = UUID.randomUUID();
    this.ownerSellerId = ownerSellerId;
    this.categoryId = categoryId;
    this.productName = productName;
    this.managementCode = managementCode;
    this.regularPrice = regularPrice;
    this.salePrice = salePrice;
    this.createdAt = now;
  }

  /** 상품 객체를 만든다. 입력값 규칙을 여기서 검사한다. */
  public static Product create(
      UUID ownerSellerId,
      UUID categoryId,
      String productName,
      String managementCode,
      long regularPrice,
      Long salePrice,
      Instant now) {
    if (ownerSellerId == null) {
      throw new IllegalArgumentException("판매자 정보가 없습니다.");
    }
    if (categoryId == null) {
      throw new IllegalArgumentException("카테고리는 필수입니다.");
    }
    if (productName == null || productName.isBlank()) {
      throw new IllegalArgumentException("상품명은 필수입니다.");
    }
    String name = productName.strip();
    if (name.length() > MAX_NAME_LENGTH) {
      throw new IllegalArgumentException("상품명은 50자 이하여야 합니다.");
    }
    String code = managementCode == null || managementCode.isBlank() ? null : managementCode.strip();
    if (code != null && code.length() > MAX_MANAGEMENT_CODE_LENGTH) {
      throw new IllegalArgumentException("관리코드는 50자 이하여야 합니다.");
    }
    if (regularPrice <= 0) {
      throw new IllegalArgumentException("정상 판매가는 0원보다 커야 합니다.");
    }
    if (salePrice != null && (salePrice < 0 || salePrice > regularPrice)) {
      throw new IllegalArgumentException("할인가는 0원 이상, 정상 판매가 이하여야 합니다.");
    }
    return new Product(ownerSellerId, categoryId, name, code, regularPrice, salePrice, now);
  }

  /** 실제 판매 가격. 할인가가 없으면 정상가. */
  public long sellingPrice() {
    return salePrice == null ? regularPrice : salePrice;
  }
}
