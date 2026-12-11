package com.teamon5.livepick.product.application.port.out;

import java.util.UUID;

public interface ShopOwnership {

  String authorizedShopName(UUID accountId, UUID shopUuid);
}
