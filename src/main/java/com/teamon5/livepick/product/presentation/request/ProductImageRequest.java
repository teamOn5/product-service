package com.teamon5.livepick.product.presentation.request;

import com.teamon5.livepick.product.application.ProductContents.Image;
import jakarta.validation.constraints.Max;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import java.util.function.Function;
import org.hibernate.validator.constraints.URL;

public record ProductImageRequest(
    @Size(max = 1000) @URL(regexp = "(?i)^https?://.+") String imageUrl,
    @Pattern(regexp = "image/(jpeg|png|webp)") String contentType,
    @Positive @Max(10 * 1024 * 1024) Long sizeBytes,
    UUID mediaId) {

  @AssertTrue(message = "mediaId 또는 이미지 URL·형식·크기를 입력해 주세요.")
  @Schema(hidden = true)
  public boolean isSourceValid() {
    return mediaId == null
        ? imageUrl != null && !imageUrl.isBlank() && contentType != null && sizeBytes != null
        : imageUrl == null && contentType == null && sizeBytes == null;
  }

  Image toImage(Function<UUID, Image> resolve) {
    return mediaId == null ? new Image(null, imageUrl, contentType, sizeBytes)
        : resolve.apply(mediaId);
  }
}
