package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.application.ProductContents.Option;
import com.teamon5.livepick.product.application.ProductContents.Selection;
import com.teamon5.livepick.product.application.port.out.InventoryReadPort;
import com.teamon5.livepick.product.domain.models.ProductOptionReadEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
class JpaInventoryReadAdapter implements InventoryReadPort {

  private final ProductOptionReadRepository reads;
  private final JsonMapper json;

  @Override
  public Optional<Option> findOption(long productId, UUID optionUuid, long regularPrice) {
    return reads.findByProductIdAndCombinationUuid(productId, optionUuid)
        .map(row -> option(row, regularPrice));
  }

  @Override
  public OptionPage findOptions(long productId, int page, int size, long regularPrice) {
    var rows = reads.findByProductIdOrderByOptionCombinationId(productId, PageRequest.of(page, size));
    return new OptionPage(rows.map(row -> option(row, regularPrice)).getContent(), page, size,
        rows.getTotalElements());
  }

  private Option option(ProductOptionReadEntity row, long regularPrice) {
    List<Selection> values = row.getOptionValues() == null ? List.of()
        : json.readValue(row.getOptionValues(), new TypeReference<List<Selection>>() {});
    return new Option(row.getCombinationUuid(), values, row.getRegularUnitPrice() - regularPrice,
        row.getStockQuantity());
  }
}
