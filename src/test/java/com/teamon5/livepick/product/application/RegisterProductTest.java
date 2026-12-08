package com.teamon5.livepick.product.application;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.teamon5.livepick.product.domain.ProductRegistration;
import com.teamon5.livepick.product.domain.ProductRegistration.SaleStatus;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RegisterProductTest {
  private static final String REQUEST_KEY = "product-request-1";
  private final UUID sellerId = UUID.randomUUID();
  private final UUID shopId = UUID.randomUUID();
  private final UUID categoryId = UUID.randomUUID();

  @Test
  void returnsStoredIdAndFingerprintsNormalizedRequests() {
    UUID storedId = UUID.randomUUID();
    List<byte[]> fingerprints = new ArrayList<>();
    var useCase = new RegisterProduct((seller, shop, key, fingerprint, id, product) -> {
      assertEquals(sellerId, seller);
      assertEquals(shopId, shop);
      assertEquals(REQUEST_KEY, key);
      assertEquals("상품", product.name());
      fingerprints.add(fingerprint);
      return storedId;
    });

    assertEquals(storedId, useCase.execute(sellerId, shopId, REQUEST_KEY, product(" 상품 ", 1000L)));
    assertEquals(storedId, useCase.execute(sellerId, shopId, REQUEST_KEY, product("상품", 1000L)));
    useCase.execute(sellerId, shopId, REQUEST_KEY, product("상품", 1200L));

    assertArrayEquals(fingerprints.get(0), fingerprints.get(1));
    assertFalse(Arrays.equals(fingerprints.get(0), fingerprints.get(2)));
  }

  @Test
  void rejectsMissingFieldsAndInvalidPrices() {
    assertThrows(IllegalArgumentException.class,
        () -> new ProductRegistration(categoryId, "상품", "설명", 1000, 1100L, SaleStatus.ON_SALE));
    assertThrows(IllegalArgumentException.class,
        () -> new ProductRegistration(categoryId, "상품", null, 1000, null, SaleStatus.ON_SALE));
    assertThrows(IllegalArgumentException.class,
        () -> new ProductRegistration(categoryId, "상품", "설명", 1000, null, null));
  }

  @Test
  void rejectsInvalidRequestKeyBeforeCallingStorage() {
    var useCase = new RegisterProduct((seller, shop, key, fingerprint, id, product) -> {
      throw new AssertionError("Storage should not be called");
    });
    assertThrows(IllegalArgumentException.class,
        () -> useCase.execute(sellerId, shopId, "invalid key", product("상품", 1000L)));
  }

  @Test
  void propagatesRequestConflict() {
    var useCase = new RegisterProduct((seller, shop, key, fingerprint, id, product) -> {
      throw new ProductRegistrationStore.Rejected(ProductRegistrationStore.Failure.REQUEST_KEY_REUSED);
    });
    var rejection = assertThrows(ProductRegistrationStore.Rejected.class,
        () -> useCase.execute(sellerId, shopId, REQUEST_KEY, product("상품", 1000L)));
    assertEquals(ProductRegistrationStore.Failure.REQUEST_KEY_REUSED, rejection.reason());
  }

  private ProductRegistration product(String name, long price) {
    return new ProductRegistration(categoryId, name, "설명", price, null, SaleStatus.ON_SALE);
  }
}
