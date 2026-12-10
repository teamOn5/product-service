package com.teamon5.livepick.product.presentation.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record InternalProductLookupRequest(
    @Schema(description = "조회할 상품 UUID 목록. 같은 쿼리 키를 반복해 전달합니다.",
        example = "[\"ca0bcaf9-c946-4394-880a-f8faf98f94be\"]")
    @NotEmpty @Size(max = 100) List<@NotNull UUID> productUuids) {}
