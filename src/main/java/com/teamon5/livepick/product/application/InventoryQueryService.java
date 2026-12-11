package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.application.ProductContents.Option;
import com.teamon5.livepick.product.application.port.out.InventoryReadPort;
import com.teamon5.livepick.product.application.port.out.InventoryReadPort.OptionPage;
import com.teamon5.livepick.product.infrastructure.ShopClient;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryQueryService {

  private final InventoryReadPort reads;
  private final ShopClient shops;
  private final ProductAccessPolicy access;

  public Option getOption(UUID actor, UUID shop, UUID product, UUID option) {
    shops.authorizedShopName(actor, shop);
    var owned = access.ownedProduct(actor, shop, product);
    return reads.findOption(owned.getProductId(), option, owned.getRegularPrice())
        .orElseThrow(ProductOptionService.OptionNotFound::new);
  }

  public OptionPage listOptions(UUID actor, UUID shop, UUID product, int page, int size) {
    shops.authorizedShopName(actor, shop);
    var owned = access.ownedProduct(actor, shop, product);
    return reads.findOptions(owned.getProductId(), page, size, owned.getRegularPrice());
  }
}
