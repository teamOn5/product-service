package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.application.port.in.OrderInventory.Item;
import com.teamon5.livepick.product.application.port.out.OrderInventoryStore;
import com.teamon5.livepick.product.domain.models.ProductOutboxEntity;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
@RequiredArgsConstructor
class JpaOrderInventoryStore implements OrderInventoryStore {

  private final EntityManager em;
  private final JsonMapper json;
  private final ProductOptionCombinationRepository options;
  private final ProductRepository products;

  @Override
  public Order lock(UUID orderId) {
    em.createNativeQuery("""
        INSERT INTO order_inventory_reservation (order_uuid, state, reservation_items)
        VALUES (:uuid, 'NEW', '[]')
        ON DUPLICATE KEY UPDATE order_uuid = order_uuid
        """).setParameter("uuid", orderId.toString()).executeUpdate();
    Object[] row = (Object[]) em.createNativeQuery("""
        SELECT id, state, UNIX_TIMESTAMP(expires_at) * 1000, reservation_items FROM order_inventory_reservation
        WHERE order_uuid = :uuid FOR UPDATE
        """).setParameter("uuid", orderId.toString()).getSingleResult();
    return new Order(((Number) row[0]).longValue(), orderId, State.valueOf((String) row[1]),
        row[2] == null ? null : Instant.ofEpochMilli(((Number) row[2]).longValue()),
        json.readValue((String) row[3], new TypeReference<List<Line>>() {}));
  }

  @Override
  public UUID resolveOption(UUID productUuid, UUID optionUuid) {
    var product = products.findByProductUuidAndDeletedAtIsNullAndDisplayedTrueAndProductStatusNot(
        productUuid, "DRAFT").orElseThrow(
            com.teamon5.livepick.product.application.ProductCatalog.ProductNotFound::new);
    long id = product.getProductId();
    if (optionUuid != null) {
      return options.findByProductIdAndCombinationUuidAndCombinationStatus(id, optionUuid, "ACTIVE")
          .orElseThrow(com.teamon5.livepick.product.application.ProductOptionService.OptionNotFound::new)
          .getCombinationUuid();
    }
    return options.findDefaultOption(id)
        .orElseThrow(com.teamon5.livepick.product.application.ProductOptionService.OptionNotFound::new);
  }

  @Override
  public List<Item> lockProducts(List<Item> items) {
    items.stream().map(item -> options.productIdOf(item.optionUuid())
        .orElseThrow(com.teamon5.livepick.product.application.ProductOptionService.OptionNotFound::new))
        .distinct().sorted().forEach(id -> products.findForUpdateByProductId(id).orElseThrow());
    return items;
  }

  @Override
  public void save(Order order) {
    em.createNativeQuery("""
        UPDATE order_inventory_reservation SET state = :state, expires_at = FROM_UNIXTIME(:expires / 1000.000),
        reservation_items = :lines WHERE id = :id
        """).setParameter("state", order.state().name())
        .setParameter("expires", order.expiresAt() == null ? null : order.expiresAt().toEpochMilli())
        .setParameter("lines", json.writeValueAsString(order.lines()))
        .setParameter("id", order.id()).executeUpdate();
  }

  @Override
  public void rejectPayment(Order order) {
    UUID eventId = UUID.randomUUID();
    String payload = json.writeValueAsString(Map.of("eventId", eventId,
        "type", "InventoryConfirmationRejected", "orderId", order.orderId()));
    em.persist(ProductOutboxEntity.inventoryRejection(eventId, order.id(), payload));
  }
}
