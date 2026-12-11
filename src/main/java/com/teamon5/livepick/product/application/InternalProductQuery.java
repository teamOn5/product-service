package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.infrastructure.ProductListReadRepository;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InternalProductQuery {

  private final ProductListReadRepository products;

  public InternalProductOptionSummary getProduct(UUID uuid, UUID optionUuid) {
    if (optionUuid != null) {
      return getOption(uuid, optionUuid);
    }
    var options = products.findVisibleOptions(uuid, PageRequest.of(0, 2));
    if (options.size() > 1) {
      throw new OptionSelectionRequired();
    }
    if (options.size() == 1) {
      return options.get(0);
    }
    var product = products.findVisibleSummaries(List.of(uuid)).stream().findFirst()
        .orElseThrow(ProductCatalog.ProductNotFound::new);
    return new InternalProductOptionSummary(product.productUuid(), product.shopUuid(),
        product.productName(), product.representativeImageUrl(), product.saleStatus(),
        product.minPrice(), product.maxPrice(), null, null);
  }

  public static class OptionSelectionRequired extends RuntimeException {}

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
