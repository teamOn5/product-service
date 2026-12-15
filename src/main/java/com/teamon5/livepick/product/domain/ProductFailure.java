package com.teamon5.livepick.product.domain;

import static com.teamon5.livepick.product.domain.ProductFailure.Kind.CATEGORY_UNAVAILABLE;
import static com.teamon5.livepick.product.domain.ProductFailure.Kind.REFERENCE_SERVICE_UNAVAILABLE;
import static com.teamon5.livepick.product.domain.ProductFailure.Kind.SHOP_ACCESS_DENIED;

public class ProductFailure extends RuntimeException {

  public enum Kind {
    SHOP_ACCESS_DENIED, CATEGORY_UNAVAILABLE, REFERENCE_SERVICE_UNAVAILABLE,
    DUPLICATE_OPTION, STOCK_CONFLICT, REQUEST_CONFLICT, NOT_FOR_SALE,
    INSUFFICIENT_STOCK, RESTORE_LIMIT, DEDUCTION_NOT_FOUND,
    MEDIA_NOT_FOUND, MEDIA_UPLOAD_CONFLICT, MEDIA_STORAGE_UNAVAILABLE
  }

  private final Kind reason;

  public ProductFailure(Kind reason) {
    this(reason, null);
  }

  public ProductFailure(Kind reason, Throwable cause) {
    super(reason.name(), cause);
    this.reason = reason;
  }

  public Kind reason() {
    return reason;
  }
}
