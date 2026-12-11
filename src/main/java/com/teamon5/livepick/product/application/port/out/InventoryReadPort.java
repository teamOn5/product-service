package com.teamon5.livepick.product.application.port.out;

import com.teamon5.livepick.product.application.ProductContents.Option;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InventoryReadPort {

  record OptionPage(List<Option> content, int page, int size, long totalElements) {}

  Optional<Option> findOption(long productId, UUID optionUuid, long regularPrice);
  OptionPage findOptions(long productId, int page, int size, long regularPrice);
}
