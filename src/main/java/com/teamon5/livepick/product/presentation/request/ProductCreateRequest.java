package com.teamon5.livepick.product.presentation.request;

import com.teamon5.livepick.product.application.ProductContents;
import com.teamon5.livepick.product.application.ProductContents.Image;
import com.teamon5.livepick.product.domain.ProductRegistration;
import com.teamon5.livepick.product.domain.ProductRegistration.SaleStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

public record ProductCreateRequest(
    @NotNull UUID categoryId,
    @NotBlank @Size(max = 100) String productName,
    String productDescription,
    String detailContent,
    @NotNull @Positive Long regularPrice,
    @Positive Long salePrice,
    @NotNull SaleStatus saleStatus,
    @NotNull @Valid ProductImageRequest representativeImage,
    @Size(max = 10) List<@NotNull @Valid ProductImageRequest> images,
    @Size(max = 10) List<@NotNull @Valid ProductImageRequest> detailImages,
    @NotNull @Size(min = 1) List<@NotNull @Valid ProductOptionRequest> options) {

  @AssertTrue(message = "할인가는 정가 이하여야 합니다.")
  @Schema(hidden = true)
  public boolean isPriceValid() {
    return salePrice == null || regularPrice == null || salePrice <= regularPrice;
  }

  @AssertTrue(message = "등록할 상품의 판매 상태를 선택해 주세요.")
  @Schema(hidden = true)
  public boolean isSaleStatusValid() {
    return saleStatus != SaleStatus.DRAFT;
  }

  public ProductRegistration toRegistration() {
    return new ProductRegistration(categoryId, productName, productDescription, detailContent,
        regularPrice, salePrice, saleStatus);
  }

  public ProductContents toContents(Function<UUID, Image> resolve) {
    return new ProductContents(representativeImage.toImage(resolve),
        images == null ? List.of() : images.stream().map(image -> image.toImage(resolve)).toList(),
        detailImages == null ? List.of()
            : detailImages.stream().map(image -> image.toImage(resolve)).toList(),
        options.stream().map(ProductOptionRequest::toOption).toList());
  }
}
