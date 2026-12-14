package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.application.port.in.InventoryCommands;
import com.teamon5.livepick.product.application.port.out.InventoryMovementStore;
import com.teamon5.livepick.product.application.port.out.InventoryMovementStore.Receipt;
import com.teamon5.livepick.product.application.port.out.InventoryMovementStore.Stock;
import com.teamon5.livepick.product.domain.ProductFailure;
import com.teamon5.livepick.product.domain.ProductFailure.Kind;
import com.teamon5.livepick.product.domain.ProductInputException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class InventoryCommandService implements InventoryCommands {

  private final InventoryMovementStore store;

  @Override
  public Result deduct(UUID request, UUID orderItem, UUID option, int quantity) {
    requirePositive(quantity);
    var existing = store.receipt(request);
    if (existing.isPresent()) {
      return replay(existing.get(), request, orderItem, option, -quantity);
    }
    var stock = store.lockStock(option);
    return move(stock, request, orderItem, -quantity, 0);
  }

  @Override
  public Result restore(UUID request, UUID deduction, int quantity) {
    requirePositive(quantity);
    var prior = store.receipt(request);
    if (prior.isPresent()) {
      return replay(prior.get(), deduction, deduction, prior.get().option(), quantity);
    }
    var original = store.receipt(deduction).filter(row -> row.change() < 0)
        .orElseThrow(() -> new ProductFailure(Kind.DEDUCTION_NOT_FOUND));
    var stock = store.lockStock(original.option());
    return move(stock, request, deduction, quantity, -original.change());
  }

  private Result move(Stock stock, UUID request, UUID reference, int delta, int deducted) {
    UUID deduction = delta < 0 ? request : reference;
    // A concurrent retry can commit while this request waits for the stock lock.
    var prior = store.receipt(request);
    if (prior.isPresent()) {
      return replay(prior.get(), deduction, reference, stock.option(), delta);
    }
    if (delta < 0 && !stock.forSale()) {
      throw new ProductFailure(Kind.NOT_FOR_SALE);
    }
    if (delta > 0 && store.restoredQuantity(deduction) + delta > deducted) {
      throw new ProductFailure(Kind.RESTORE_LIMIT);
    }
    long remaining = (long) stock.quantity() + delta;
    if (remaining < 0) {
      throw new ProductFailure(Kind.INSUFFICIENT_STOCK);
    }
    if (remaining > Integer.MAX_VALUE) {
      throw new ProductFailure(Kind.RESTORE_LIMIT);
    }
    int after = (int) remaining;
    store.record(stock, request, reference, delta, after);
    return new Result(deduction, delta, after);
  }

  private Result replay(Receipt prior, UUID deduction, UUID reference, UUID option, int delta) {
    if (!option.equals(prior.option()) || !reference.equals(prior.reference())
        || delta != prior.change()) {
      throw new ProductFailure(Kind.REQUEST_CONFLICT);
    }
    return new Result(deduction, delta, prior.after());
  }

  private void requirePositive(int quantity) {
    if (quantity < 1) {
      throw new ProductInputException("수량은 양의 정수여야 합니다.");
    }
  }
}
