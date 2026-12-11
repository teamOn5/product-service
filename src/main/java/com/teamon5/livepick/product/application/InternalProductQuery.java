package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.infrastructure.ProductListReadRepository;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InternalProductQuery {

  private final ProductListReadRepository products;

  public InternalProductSummary getProduct(UUID uuid) {
    return products.findVisibleSummaries(List.of(uuid)).stream().findFirst()
        .orElseThrow(ProductCatalog.ProductNotFound::new);
  }

  public InternalProductOptionSummary getOption(UUID productUuid, UUID productOptionUuid) {
    return products.findVisibleOption(productUuid, productOptionUuid)
        .orElseThrow(ProductOptionService.OptionNotFound::new);
  }

  public List<InternalProductSummary> getProducts(List<UUID> uuids) {
    var ids = uuids.stream().distinct().toList();
    var found = products.findVisibleSummaries(ids).stream()
        .collect(Collectors.toMap(InternalProductSummary::productUuid, Function.identity()));
    return ids.stream().filter(found::containsKey).map(found::get).toList();
  }
}
