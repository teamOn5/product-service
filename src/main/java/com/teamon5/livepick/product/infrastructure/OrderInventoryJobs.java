package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.application.port.in.OrderInventory;
import com.teamon5.livepick.product.domain.models.ProductOutboxEntity;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "livepick.inventory.order-events.enabled", havingValue = "true")
class OrderInventoryJobs {

  private final OrderInventory orders;
  private final EntityManager em;
  private final TransactionTemplate transactions;
  private final KafkaTemplate<String, String> kafka;
  private final JsonMapper json;
  private final Validator validator;

  @Value("${livepick.inventory.product-topic:product.events}")
  private String productTopic;

  record Event(@NotNull UUID eventId, @NotNull String type, @NotNull UUID orderId,
               Boolean wasPaid) {}

  @KafkaListener(topics = "${livepick.inventory.order-topic:order.events}",
      groupId = "product-service-inventory")
  void onOrderEvent(String payload) {
    var event = json.readValue(payload, Event.class);
    if (!"OrderPaid".equals(event.type()) && !"OrderCanceled".equals(event.type())) {
      return;
    }
    var violations = validator.validate(event);
    if (!violations.isEmpty()) {
      throw new ConstraintViolationException(violations);
    }
    if ("OrderPaid".equals(event.type())) {
      orders.paid(event.orderId());
    } else {
      if (event.wasPaid() == null) {
        throw new IllegalArgumentException("OrderCanceled requires wasPaid");
      }
      orders.canceled(event.orderId(), event.wasPaid());
    }
  }

  @Scheduled(fixedDelayString = "${livepick.inventory.expiry-interval-ms:5000}")
  void expireReservations() {
    var expired = transactions.execute(status -> em.createNativeQuery("""
        SELECT order_uuid FROM order_inventory_reservation
        WHERE state = 'RESERVED' AND expires_at <= CURRENT_TIMESTAMP(3)
        ORDER BY expires_at LIMIT 100
        """, String.class).getResultList());
    for (var id : expired) {
      try {
        orders.expire(UUID.fromString((String) id));
      } catch (RuntimeException ex) {
        log.error("Inventory expiry failed for order {}", id, ex);
      }
    }
  }

  @Scheduled(fixedDelayString = "${livepick.inventory.outbox-interval-ms:5000}")
  void publishRejection() {
    transactions.executeWithoutResult(status -> {
      var events = em.createQuery("""
          select e from ProductOutboxEntity e
          where e.eventStatus = 'PENDING' and e.eventType = 'InventoryConfirmationRejected'
          order by e.outboxId
          """, ProductOutboxEntity.class)
          .setMaxResults(1).setLockMode(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
          .getResultList();
      for (var event : events) {
        try {
          var orderId = json.readTree(event.getPayload()).get("orderId").asString();
          kafka.send(productTopic, orderId, event.getPayload()).get(5, TimeUnit.SECONDS);
          event.published();
        } catch (InterruptedException ex) {
          Thread.currentThread().interrupt();
          throw new IllegalStateException("Inventory event publication interrupted", ex);
        } catch (ExecutionException | TimeoutException ex) {
          throw new IllegalStateException("Inventory event publication failed", ex);
        }
      }
    });
  }
}
