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
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import org.springframework.beans.factory.annotation.Value;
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

  @Value("${livepick.inventory.reservation-ttl:20m}")
  private Duration reservationTtl;

  @Override
  public void reserveStock(UUID id, List<StockItem> items) {
    var order = orders.lock(id);
    var requested = new ArrayList<Item>();
    for (int i = 0; i < items.size(); i++) {
      var item = items.get(i);
      requested.add(new Item(temporaryItemId(id, i),
          orders.resolveOption(item.productUuid(), item.optionCombinationUuid()), item.quantity()));
    }
    if (order.state() == State.NEW) {
      reserve(id, Instant.now().plus(reservationTtl), requested);
      return;
    }
    var stock = Comparator.comparing(Item::optionUuid).thenComparingInt(Item::quantity);
    var original = order.lines().stream()
        .map(line -> new Item(null, line.optionUuid(), line.quantity())).sorted(stock).toList();
    var retry = requested.stream()
        .map(item -> new Item(null, item.optionUuid(), item.quantity())).sorted(stock).toList();
    if (!original.equals(retry)
        || (order.state() != State.RESERVED && order.state() != State.CONFIRMED)) {
      throw new ProductFailure(Kind.REQUEST_CONFLICT);
    }
  }

  private UUID temporaryItemId(UUID orderId, int index) {
    return UUID.nameUUIDFromBytes((orderId + ":stock:" + index).getBytes(StandardCharsets.UTF_8));
  }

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
    paid(id, List.of());
  }

  @Override
  public void paid(UUID id, List<PaidItem> items) {
    var order = orders.lock(id);
    switch (order.state()) {
      case RESERVED -> {
        if (order.expiresAt().isAfter(Instant.now())) {
          var lines = bindOrderItems(order, items);
          orders.save(new Order(order.id(), id, State.CONFIRMED, order.expiresAt(), lines));
          return;
        }
        restore(order);
        reject(order);
      }
      case RELEASED -> {
        if (!order.lines().isEmpty()) {
          reject(order);
        }
      }
      case NEW -> { }
      case CONFIRMED, RESTORED, PAYMENT_REJECTED -> { }
    }
  }

  private List<Line> bindOrderItems(Order order, List<PaidItem> items) {
    if (order.lines().stream().noneMatch(line -> line.orderItemUuid().equals(
        temporaryItemId(order.orderId(), 0)))) {
      return order.lines();
    }
    var remaining = new ArrayList<>(order.lines());
    var bound = new ArrayList<Line>();
    for (var item : items) {
      UUID option = item.optionCombinationUuid();
      if (option == null) {
        option = orders.resolveOption(item.productUuid(), null);
      }
      UUID optionId = option;
      var line = remaining.stream().filter(row -> row.optionUuid().equals(optionId)
          && row.quantity() == item.quantity()).findFirst()
          .orElseThrow(() -> new ProductInputException("결제 항목과 재고 예약이 일치하지 않습니다."));
      remaining.remove(line);
      bound.add(new Line(item.orderItemUuid(), optionId, line.quantity(), line.deductionId()));
    }
    if (!remaining.isEmpty() || bound.stream().map(Line::orderItemUuid).distinct().count() != bound.size()) {
      throw new ProductInputException("결제 항목과 재고 예약이 일치하지 않습니다.");
    }
    return bound;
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
  public void cancelItems(UUID id, boolean wasPaid, boolean full, List<CanceledItem> items) {
    if (!wasPaid && full) {
      canceled(id, false);
      return;
    }
    if (!wasPaid || items.isEmpty()) {
      throw new ProductInputException("취소할 결제 완료 주문 항목이 필요합니다.");
    }
    var order = orders.lock(id);
    if (order.state() != State.CONFIRMED) {
      return;
    }
    var quantities = new java.util.HashMap<UUID, Integer>();
    for (var item : items) {
      if (item.orderItemUuid() == null || item.quantity() < 1
          || quantities.putIfAbsent(item.orderItemUuid(), item.quantity()) != null) {
        throw new ProductInputException("주문 취소 항목이 올바르지 않습니다.");
      }
    }
    var selected = order.lines().stream()
        .filter(line -> quantities.containsKey(line.orderItemUuid())).toList();
    if (selected.size() != quantities.size()
        || selected.stream().anyMatch(line -> quantities.get(line.orderItemUuid()) != line.quantity())
        || (full && order.lines().stream()
            .anyMatch(line -> !line.restored() && !quantities.containsKey(line.orderItemUuid())))) {
      throw new ProductInputException("취소 항목과 예약 항목이 일치하지 않습니다.");
    }
    restoreLines(selected);
    var updated = order.lines().stream().map(line -> quantities.containsKey(line.orderItemUuid())
        ? new Line(line.orderItemUuid(), line.optionUuid(), line.quantity(), line.deductionId(), true)
        : line).toList();
    State state = updated.stream().allMatch(Line::restored) ? State.RESTORED : State.CONFIRMED;
    orders.save(new Order(order.id(), id, state, order.expiresAt(), updated));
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
    restoreLines(order.lines());
  }

  private void restoreLines(List<Line> lines) {
    var pending = lines.stream().filter(line -> !line.restored()).toList();
    orders.lockProducts(pending.stream()
        .map(line -> new Item(line.orderItemUuid(), line.optionUuid(), line.quantity())).toList());
    for (var line : pending) {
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
