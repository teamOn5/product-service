package com.teamon5.livepick.product.presentation.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;

public record ProductOptionUpdateRequest(@NotNull @Min(0) Long additionalPrice) {}
