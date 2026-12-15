package com.teamon5.livepick.product.presentation.request;

import com.teamon5.livepick.product.application.ProductMediaService;
import com.teamon5.livepick.product.application.ProductMediaService.Purpose;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ProductMediaUploadRequest(
    @NotBlank @Size(max = 255) String originalFileName,
    @NotBlank @Pattern(regexp = "image/(jpeg|png|webp)") String contentType,
    @NotNull @Positive @Max(ProductMediaService.MAX_BYTES) Long fileSize,
    @NotNull Purpose purpose) {}
