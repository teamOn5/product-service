package com.teamon5.livepick.cart.presentation.request;

import com.teamon5.livepick.cart.application.CartService.Scope;
import com.teamon5.livepick.cart.domain.models.CartShop.CouponMode;
import com.teamon5.livepick.product.presentation.request.StockQuantity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class CartRequests {

  private CartRequests() {}

  public record AddItemRequest(@NotNull UUID optionCombinationId,
                               @NotNull @StockQuantity @Positive Integer quantity) {}

  public record UpdateItemRequest(@StockQuantity @Positive Integer quantity,
                                  UUID optionCombinationId) {

    @AssertTrue
    @Schema(hidden = true)
    public boolean isChangeSpecified() {
      return quantity != null || optionCombinationId != null;
    }
  }

  public record DeleteItemsRequest(@NotEmpty @Size(max = 100) List<@NotNull UUID> itemIds) {}

  public record SelectionRequest(@NotNull Scope scope, @NotNull Boolean selected,
                                 @Size(max = 100) List<@NotNull UUID> itemIds, UUID cartShopId) {

    @AssertTrue
    @Schema(hidden = true)
    public boolean isTargetValid() {
      if (scope == null) {
        return true;
      }
      boolean noItems = itemIds == null || itemIds.isEmpty();
      return switch (scope) {
        case ITEM -> !noItems && cartShopId == null;
        case SHOP -> noItems && cartShopId != null;
        case ALL -> noItems && cartShopId == null;
      };
    }
  }

  public record CouponRequest(@NotNull CouponMode mode, UUID userCouponId) {

    @AssertTrue
    @Schema(hidden = true)
    public boolean isCouponChoiceValid() {
      return mode == null || (mode == CouponMode.MANUAL) == (userCouponId != null);
    }
  }
}
