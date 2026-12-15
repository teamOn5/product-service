package com.teamon5.livepick.cart.application;

import com.teamon5.livepick.cart.domain.models.CartProduct.Availability;
import com.teamon5.livepick.cart.domain.models.CartShop.CouponMode;
import java.util.List;
import java.util.UUID;

public record CartResponse(int itemCount, int selectedItemCount, boolean allSelected,
                           int soldOutItemCount, boolean canCheckout, List<Shop> shops,
                           Totals totals) {

  public record Item(UUID cartItemId, UUID productId, UUID optionCombinationId, String productName,
                     String optionLabel, int quantity, boolean selected, String imageUrl,
                     Availability availability, Long regularUnitPrice, Long saleUnitPrice,
                     Long lineAmount, String deliveryDescription) {}

  public record Shop(UUID cartShopId, UUID shopId, String shopName, boolean selected,
                     List<Item> items, ShippingPolicy shippingPolicy, Coupon coupon,
                     Totals totals) {}

  public record ShippingPolicy(String type, Long baseFee, Long freeShippingThreshold) {
    public Long fee(long subtotal, boolean hasSelectedItems) {
      if (!hasSelectedItems || "FREE".equals(type)) {
        return 0L;
      }
      if ("CONDITIONAL_FREE".equals(type) && subtotal >= freeShippingThreshold) {
        return 0L;
      }
      return baseFee;
    }
  }

  public record Coupon(CouponMode mode, Integer ownedCouponCount, UUID appliedUserCouponId,
                       String appliedCouponName, long discountAmount) {}

  public record CouponOption(UUID userCouponId, String name, boolean eligible,
                             long estimatedDiscount, String ineligibleReason) {}

  public record Coupons(int ownedCouponCount, UUID recommendedUserCouponId,
                        List<CouponOption> coupons) {}

  public record Totals(long itemsAmount, Long shippingAmount, long couponDiscount,
                       Long estimatedPayableAmount) {
    public static Totals of(long items, Long shipping, long coupon) {
      Long payable = shipping == null ? null : items + shipping - coupon;
      return new Totals(items, shipping, coupon, payable);
    }
  }

  public record Options(UUID currentOptionCombinationId, List<Option> options) {}

  public record Option(UUID optionCombinationId, String optionLabel, long saleUnitPrice,
                       Availability availability) {}
}
