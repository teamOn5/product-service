package com.teamon5.livepick.product.presentation.request;

import com.teamon5.livepick.product.application.ManageProducts.Patch;
import com.teamon5.livepick.product.application.ProductContents;
import com.teamon5.livepick.product.domain.ProductRegistration.SaleStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record ProductUpdateRequest(
    UUID categoryUuid,
    @Size(max = 100) @Pattern(regexp = "(?s).*\\S.*") String productName,
    String productDescription,
    String detailContent,
    @Positive Long regularPrice,
    @Positive Long salePrice,
    boolean clearSalePrice,
    SaleStatus saleStatus,
    @Valid ProductImageRequest representativeImage,
    @Size(max = 10) List<@NotNull @Valid ProductImageRequest> images,
    @Size(max = 10) List<@NotNull @Valid ProductImageRequest> detailImages,
    @Size(min = 1) List<@NotNull @Valid ProductOptionRequest> options) {

  @AssertTrue(message = "할인가 설정과 해제를 동시에 요청할 수 없습니다.")
  @Schema(hidden = true)
  public boolean isSalePriceChangeValid() {
    return !clearSalePrice || salePrice == null;
  }

  @AssertTrue(message = "할인가는 정가 이하여야 합니다.")
  @Schema(hidden = true)
  public boolean isPriceValid() {
    return salePrice == null || regularPrice == null || salePrice <= regularPrice;
  }

  @AssertTrue(message = "수정할 상품의 판매 상태를 선택해 주세요.")
  @Schema(hidden = true)
  public boolean isSaleStatusValid() {
    return saleStatus != SaleStatus.DRAFT;
  }

  public Patch toPatch() {
    return new Patch(categoryUuid, productName, productDescription, detailContent,
        regularPrice, salePrice, clearSalePrice, saleStatus);
  }

  public ProductContents toContents() {
    return new ProductContents(representativeImage == null ? null : representativeImage.toImage(),
        images == null ? null : images.stream().map(ProductImageRequest::toImage).toList(),
        detailImages == null ? null : detailImages.stream().map(ProductImageRequest::toImage).toList(),
        options == null ? null : options.stream().map(ProductOptionRequest::toOption).toList());
  }
}
