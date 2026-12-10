package com.teamon5.livepick.product.domain;

import java.util.UUID;

public record ProductRegistration(
    UUID categoryId,
    String name,
    String description,
    String detailContent,
    long regularPrice,
    Long salePrice,
    SaleStatus saleStatus) {

  public enum SaleStatus {
    DRAFT,
    ON_SALE,
    SALE_ENDED,
    SCHEDULED
  }

  public ProductRegistration(UUID categoryId, String name, String legacyDetail,
      long regularPrice, Long salePrice, SaleStatus saleStatus) {
    this(categoryId, name, null, requireDetail(legacyDetail), regularPrice, salePrice, saleStatus);
  }

  public ProductRegistration {
    if (categoryId == null) {
      throw new IllegalArgumentException("카테고리를 선택해 주세요.");
    }
    name = name == null ? "" : name.strip();
    if (name.isEmpty() || name.length() > 100) {
      throw new IllegalArgumentException("상품명은 1~100자여야 합니다.");
    }
    if (regularPrice <= 0 || (salePrice != null && (salePrice <= 0 || salePrice > regularPrice))) {
      throw new IllegalArgumentException("정가와 할인가를 확인해 주세요.");
    }
    if (saleStatus == null) {
      throw new IllegalArgumentException("판매 상태를 선택해 주세요.");
    }
  }

  private static String requireDetail(String detail) {
    if (detail == null || detail.isBlank()) {
      throw new IllegalArgumentException("상품 상세 설명을 입력해 주세요.");
    }
    return detail;
  }

  public long effectiveSalePrice() {
    return salePrice == null ? regularPrice : salePrice;
  }
}
