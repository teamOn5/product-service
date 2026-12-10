package com.teamon5.livepick.product.presentation.request;

import com.teamon5.livepick.product.application.ProductContents.Image;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

public record ProductImageRequest(
    @NotBlank @Size(max = 1000) @URL(regexp = "(?i)^https?://.+") String imageUrl,
    @NotBlank @Pattern(regexp = "image/(jpeg|png|webp)") String contentType,
    @NotNull @Positive @Max(10 * 1024 * 1024) Long sizeBytes) {

  Image toImage() {
    return new Image(null, imageUrl, contentType, sizeBytes);
  }
}
