package com.teamon5.livepick.cart.domain.models;

import java.util.UUID;

public record CartProduct(UUID optionId, UUID productId, UUID shopId, String productName,
                          String shopName, String optionLabel, String imageUrl,
                          long regularUnitPrice, long saleUnitPrice, int stock, boolean forSale) {

  public enum Availability { AVAILABLE, SOLD_OUT, NOT_FOR_SALE }

  public Availability availability(int quantity) {
    if (!forSale) {
      return Availability.NOT_FOR_SALE;
    }
    return stock < quantity ? Availability.SOLD_OUT : Availability.AVAILABLE;
  }
}
