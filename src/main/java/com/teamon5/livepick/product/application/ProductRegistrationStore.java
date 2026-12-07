package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.domain.ProductRegistration;
import java.util.UUID;

public interface ProductRegistrationStore {
  UUID register(
      UUID sellerId, UUID shopId, String requestKey, byte[] fingerprint,
      UUID productId, ProductRegistration product);

  enum Failure {
    SHOP_ACCESS_DENIED,
    CATEGORY_UNAVAILABLE,
    REQUEST_KEY_REUSED,
    REFERENCE_SERVICE_UNAVAILABLE
  }

  final class Rejected extends RuntimeException {
    private final Failure reason;

    public Rejected(Failure reason) {
      super(reason.name());
      this.reason = reason;
    }

    public Rejected(Failure reason, Throwable cause) {
      super(reason.name(), cause);
      this.reason = reason;
    }

    public Failure reason() {
      return reason;
    }
  }
}
