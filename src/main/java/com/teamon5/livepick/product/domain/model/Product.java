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

