package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.application.port.out.InventoryMovementStore;
import com.teamon5.livepick.product.application.port.out.ShopOwnership;
import com.teamon5.livepick.product.domain.ProductFailure;
import com.teamon5.livepick.product.domain.ProductFailure.Kind;
import com.teamon5.livepick.product.domain.ProductInputException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class SellerInventoryCommands {

  private final ShopOwnership shops;
  private final InventoryMovementStore inventory;

  public record Stock(UUID optionUuid, int stockQuantity) {}

  public Stock save(UUID actor, UUID shop, UUID product, UUID option, Integer expected, int quantity) {
    shops.authorizedShopName(actor, shop);
    var stock = inventory.lockSellerStock(actor, shop, product, option);
    if (quantity < 0 || (expected != null && expected < 0)) {
      throw new ProductInputException("기존 수량과 목표 수량에 0 이상의 정수를 입력해 주세요.");
    }
    if (expected == null && stock.quantity() != null) {
      throw new ProductFailure(Kind.STOCK_CONFLICT);
    }
    if (expected != null && stock.quantity() == null) {
      throw new InventoryNotFound();
    }
    if (expected != null && !expected.equals(stock.quantity())) {
      throw new ProductFailure(Kind.STOCK_CONFLICT);
    }
    inventory.saveSellerStock(stock, actor, quantity);
    return new Stock(option, quantity);
  }

  public static class InventoryNotFound extends RuntimeException {}
}
