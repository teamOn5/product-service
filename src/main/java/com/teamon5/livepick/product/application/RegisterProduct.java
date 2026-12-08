package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.domain.ProductRegistration;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public final class RegisterProduct {
  private static final Pattern REQUEST_KEY = Pattern.compile("[A-Za-z0-9._:-]{1,100}");

  private final ProductRegistrationStore store;

  public RegisterProduct(ProductRegistrationStore store) {
    this.store = Objects.requireNonNull(store);
  }

  public UUID execute(UUID sellerId, UUID shopId, String requestKey, ProductRegistration product) {
    Objects.requireNonNull(sellerId);
    Objects.requireNonNull(shopId);
    Objects.requireNonNull(product);
    if (requestKey == null || !REQUEST_KEY.matcher(requestKey).matches()) {
      throw new IllegalArgumentException("올바른 Idempotency-Key를 입력해 주세요.");
    }
    return store.register(sellerId, shopId, requestKey, fingerprint(product), UUID.randomUUID(), product);
  }

  private static byte[] fingerprint(ProductRegistration product) {
    String data = field(product.categoryId()) + field(product.name()) + field(product.description())
        + field(product.regularPrice()) + field(product.salePrice()) + field(product.saleStatus());
    try {
      return MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", ex);
    }
  }

  private static String field(Object value) {
    if (value == null) {
      return "-1:";
    }
    String text = value.toString();
    return text.length() + ":" + text;
  }
}
