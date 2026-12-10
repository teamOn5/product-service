package com.teamon5.livepick.product.application;

import java.util.List;
import java.util.UUID;

public record ProductContents(
    Image representativeImage, List<Image> images, List<Image> detailImages, List<Option> options) {

  public static ProductContents empty() {
    return new ProductContents(null, List.of(), List.of(), List.of());
  }

  public record Image(UUID imageUuid, String imageUrl, String contentType, Long sizeBytes) {}

  public record Option(
      UUID combinationUuid, List<Selection> values, long additionalPrice, int stockQuantity) {}

  public record Selection(String name, String value) {}
}
