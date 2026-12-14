package com.teamon5.livepick.product.application;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "내부 상품 옵션 카드")
public record InternalProductOptionSummary(
    UUID productUuid,
    UUID shopUuid,
    @Schema(example = "면 티셔츠") String productName,
    @Schema(nullable = true) String representativeImageUrl,
    @Schema(example = "ON_SALE") String saleStatus,
    @Schema(description = "상품의 활성 옵션을 반영한 최저가", example = "18000") long minPrice,
    @Schema(description = "상품의 활성 옵션을 반영한 최고가", example = "21000") long maxPrice,
    UUID productOptionUuid,
    @Schema(example = "블랙 / M") String optionName) {}
