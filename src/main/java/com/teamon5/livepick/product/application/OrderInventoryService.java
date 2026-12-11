package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.application.port.in.InventoryCommands;
import com.teamon5.livepick.product.application.port.in.OrderInventory;
import com.teamon5.livepick.product.application.port.out.OrderInventoryStore;
import com.teamon5.livepick.product.application.port.out.OrderInventoryStore.Line;
import com.teamon5.livepick.product.application.port.out.OrderInventoryStore.Order;
import com.teamon5.livepick.product.application.port.out.OrderInventoryStore.State;
import com.teamon5.livepick.product.domain.ProductFailure;
import com.teamon5.livepick.product.domain.ProductFailure.Kind;
import com.teamon5.livepick.product.domain.ProductInputException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class OrderInventoryService implements OrderInventory {

  private final OrderInventoryStore orders;
  private final InventoryCommands inventory;

  @Override
  public Reservation reserve(UUID id, Instant expiresAt, List<Item> items) {
    expiresAt = expiresAt.truncatedTo(ChronoUnit.MILLIS);
    var order = orders.lock(id);
    var sorted = items.stream().sorted(Comparator.comparing(Item::orderItemUuid)).toList();
    if (sorted.isEmpty() || sorted.stream().map(Item::orderItemUuid).distinct().count() != sorted.size()) {
      throw new ProductInputException("중복 없는 주문 항목을 한 개 이상 입력해 주세요.");
    }
    if (order.state() != State.NEW) {
      var original = order.lines().stream()
          .map(line -> new Item(line.orderItemUuid(), line.optionUuid(), line.quantity()))
          .sorted(Comparator.comparing(Item::orderItemUuid)).toList();
      if (!expiresAt.equals(order.expiresAt()) || !sorted.equals(original)) {
        throw new ProductFailure(Kind.REQUEST_CONFLICT);
      }
      return new Reservation(id, order.state().name(), order.expiresAt());
    }
    if (!expiresAt.isAfter(Instant.now())) {
      throw new ProductInputException("재고 예약 만료 시각은 미래여야 합니다.");
    }
    var lines = orders.lockProducts(sorted).stream().map(item -> {
      UUID deduction = UUID.randomUUID();
      inventory.deduct(deduction, item.orderItemUuid(), item.optionUuid(), item.quantity());
      return new Line(item.orderItemUuid(), item.optionUuid(), item.quantity(), deduction);
    }).toList();
    orders.save(new Order(order.id(), id, State.RESERVED, expiresAt, lines));
    return new Reservation(id, State.RESERVED.name(), expiresAt);
  }

  @Override
  public void paid(UUID id) {
    var order = orders.lock(id);
    switch (order.state()) {
      case RESERVED -> {
        if (order.expiresAt().isAfter(Instant.now())) {
          saveState(order, State.CONFIRMED);
          return;
        }
        restore(order);
        reject(order);
      }
      case NEW, RELEASED -> reject(order);
      case CONFIRMED, RESTORED, PAYMENT_REJECTED -> { }
    }
  }

  @Override
  public void canceled(UUID id, boolean wasPaid) {
    var order = orders.lock(id);
    if (order.state() == State.RESERVED || (wasPaid && order.state() == State.CONFIRMED)) {
      restore(order);
      saveState(order, wasPaid ? State.RESTORED : State.RELEASED);
    } else if (order.state() == State.NEW) {
      saveState(order, wasPaid ? State.RESTORED : State.RELEASED);
    }
  }

  @Override
  public void expire(UUID id) {
    var order = orders.lock(id);
    if (order.state() == State.RESERVED && !order.expiresAt().isAfter(Instant.now())) {
      restore(order);
      saveState(order, State.RELEASED);
    }
  }

  private void restore(Order order) {
    orders.lockProducts(order.lines().stream()
        .map(line -> new Item(line.orderItemUuid(), line.optionUuid(), line.quantity())).toList());
    for (var line : order.lines()) {
      inventory.restore(UUID.randomUUID(), line.deductionId(), line.quantity());
    }
  }

  private void reject(Order order) {
    saveState(order, State.PAYMENT_REJECTED);
    orders.rejectPayment(order);
  }

  private void saveState(Order order, State state) {
    orders.save(new Order(order.id(), order.orderId(), state, order.expiresAt(), order.lines()));
  }
}
