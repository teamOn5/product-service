package com.teamon5.livepick.product.application;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "숏폼·라이브에 연결된 상품의 표시 정보")
public record InternalProductSummary(
    @Schema(description = "상품 공개 UUID") UUID productUuid,
    @Schema(description = "상품 소속 쇼핑몰 UUID") UUID shopUuid,
    @Schema(description = "상품명", example = "면 티셔츠") String productName,
    @Schema(description = "대표 이미지 URL. 이미지가 없으면 null", nullable = true)
        String representativeImageUrl,
    @Schema(description = "상품 판매 상태", example = "ON_SALE") String saleStatus,
    @Schema(description = "할인가와 활성 옵션 추가금을 반영한 최저가(원)", example = "18000")
        long minPrice,
    @Schema(description = "할인가와 활성 옵션 추가금을 반영한 최고가(원)", example = "21000")
        long maxPrice) {}
