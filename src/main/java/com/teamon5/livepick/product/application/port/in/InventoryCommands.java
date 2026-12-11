package com.teamon5.livepick.product.application.port.in;

import java.util.UUID;

public interface InventoryCommands {

  record Result(UUID deductionUuid, int quantityChange, int quantityAfter) {}

  Result deduct(UUID requestId, UUID orderItemUuid, UUID optionUuid, int quantity);

  Result restore(UUID requestId, UUID deductionUuid, int quantity);
}
