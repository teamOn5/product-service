package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.application.ProductAccessPolicy;
import com.teamon5.livepick.product.application.ProductOptionService.OptionNotFound;
import com.teamon5.livepick.product.application.ProductViewRefresher;
import com.teamon5.livepick.product.application.port.out.InventoryMovementStore;
import com.teamon5.livepick.product.domain.ProductFailure;
import com.teamon5.livepick.product.domain.ProductFailure.Kind;
import com.teamon5.livepick.product.domain.models.ProductInventoryEntity;
import com.teamon5.livepick.product.domain.models.ProductInventoryHistoryEntity;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class JpaInventoryMovementStore implements InventoryMovementStore {

  private final ProductInventoryHistoryRepository history;
  private final ProductInventoryRepository inventories;
  private final ProductOptionCombinationRepository options;
  private final ProductRepository products;
  private final ProductViewRefresher projections;
  private final ProductAccessPolicy access;

  @Override
  public SellerStock lockSellerStock(UUID actor, UUID shop, UUID product, UUID option) {
    var owned = access.lockOwned(actor, shop, product);
    long id = options.findByProductIdAndCombinationUuidAndCombinationStatus(
        owned.getProductId(), option, "ACTIVE").orElseThrow(OptionNotFound::new)
        .getOptionCombinationId();
    Integer quantity = inventories.findByOptionCombinationId(id)
        .map(ProductInventoryEntity::getStockQuantity).orElse(null);
    return new SellerStock(owned.getProductId(), id, quantity);
  }

  @Override
  public void saveSellerStock(SellerStock stock, UUID actor, int quantity) {
    long id = stock.combinationId();
    if (stock.quantity() == null) {
      inventories.save(ProductInventoryEntity.create(id, quantity));
    } else if (stock.quantity() != quantity) {
      inventories.findByOptionCombinationId(id).orElseThrow().changeStock(quantity);
    }
    int before = stock.quantity() == null ? 0 : stock.quantity();
    if (before != quantity) {
      history.save(ProductInventoryHistoryEntity.adjustment(id, before, quantity, actor));
    }
    projections.refreshInventory(products.getReferenceById(stock.productId()));
  }

  @Override
  public Stock lockStock(UUID optionUuid) {
    long productId = options.productIdOf(optionUuid).orElseThrow(OptionNotFound::new);
    var product = products.findForUpdateByProductId(productId).orElseThrow();
    var option = options.findByCombinationUuid(optionUuid).orElseThrow();
    var inventory = inventories.findByOptionCombinationId(option.getOptionCombinationId())
        .orElseThrow(OptionNotFound::new);
    boolean forSale = product.getDeletedAt() == null && product.isDisplayed()
        && "ON_SALE".equals(product.getProductStatus()) && "ACTIVE".equals(option.getCombinationStatus());
    return new Stock(optionUuid, productId, option.getOptionCombinationId(),
        inventory.getInventoryId(), forSale, inventory.getStockQuantity());
  }

  @Override
  public Optional<Receipt> receipt(UUID request) {
    return history.findByRequestUuid(request).map(row -> {
      var uuid = options.uuidOf(row.getOptionCombinationId()).orElseThrow();
      return new Receipt(uuid, row.getReferenceUuid(), row.getQuantityChange(),
          row.getQuantityAfter());
    });
  }

  @Override
  public long restoredQuantity(UUID deduction) {
    return history.restoredQuantity(deduction);
  }

  @Override
  public void record(Stock stock, UUID request, UUID reference, int delta, int after) {
    inventories.getReferenceById(stock.inventoryId()).changeStock(after);
    try {
      history.saveAndFlush(ProductInventoryHistoryEntity.movement(
          stock.combinationId(), stock.quantity(), after, request,
          reference, delta < 0 ? "DEDUCTION" : "RESTORATION"));
    } catch (DataIntegrityViolationException ex) {
      if (ex.getCause() instanceof ConstraintViolationException violation
          && violation.getSQLException().getErrorCode() == 1062) {
        throw new ProductFailure(Kind.REQUEST_CONFLICT, ex);
      }
      throw ex;
    }
    projections.refreshInventory(products.getReferenceById(stock.productId()));
  }
}
