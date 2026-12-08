package com.teamon5.livepick.product.infrastructure;

import static com.teamon5.livepick.product.application.ProductRegistrationStore.Failure.CATEGORY_UNAVAILABLE;
import static com.teamon5.livepick.product.application.ProductRegistrationStore.Failure.REFERENCE_SERVICE_UNAVAILABLE;
import static com.teamon5.livepick.product.application.ProductRegistrationStore.Failure.SHOP_ACCESS_DENIED;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.teamon5.livepick.product.application.ProductRegistrationStore.Rejected;
import java.util.UUID;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

public final class ProductRegistrationReferences {
  private final RestClient shopClient;
  private final RestClient categoryClient;

  ProductRegistrationReferences(RestClient shopClient, RestClient categoryClient) {
    this.shopClient = shopClient;
    this.categoryClient = categoryClient;
  }

  public String authorizedShopName(UUID sellerId, UUID shopId) {
    try {
      var response = shopClient.get()
          .uri("/api/v1/seller/shop/{shopUuid}", shopId)
          .header("X-User-UUID", sellerId.toString())
          .retrieve()
          .body(new ParameterizedTypeReference<Envelope<SellerShop>>() {});
      SellerShop sellerShop = response == null ? null : response.data();
      Shop shop = sellerShop == null ? null : sellerShop.data();
      if (shop == null || !shopId.equals(shop.shopUuid())
          || sellerShop.sellerRole() == null || shop.shopStatus() == null
          || shop.shopName() == null || shop.shopName().isBlank()) {
        throw new Rejected(REFERENCE_SERVICE_UNAVAILABLE);
      }
      if (!"OWNER".equals(sellerShop.sellerRole()) || !"ACTIVE".equals(shop.shopStatus())) {
        throw new Rejected(SHOP_ACCESS_DENIED);
      }
      return shop.shopName();
    } catch (RestClientResponseException ex) {
      int status = ex.getStatusCode().value();
      if (status == 403 || status == 404 || status == 409) {
        throw new Rejected(SHOP_ACCESS_DENIED, ex);
      }
      throw new Rejected(REFERENCE_SERVICE_UNAVAILABLE, ex);
    } catch (RestClientException ex) {
      throw new Rejected(REFERENCE_SERVICE_UNAVAILABLE, ex);
    }
  }

  public String activeCategoryName(UUID categoryId) {
    try {
      var response = categoryClient.get()
          .uri("/api/v1/categories/{categoryUuid}", categoryId)
          .retrieve()
          .body(new ParameterizedTypeReference<Envelope<Category>>() {});
      Category category = response == null ? null : response.data();
      if (category == null || !categoryId.equals(category.categoryUuid())
          || category.status() == null
          || category.categoryName() == null || category.categoryName().isBlank()) {
        throw new Rejected(REFERENCE_SERVICE_UNAVAILABLE);
      }
      if (!"ACTIVE".equals(category.status())) {
        throw new Rejected(CATEGORY_UNAVAILABLE);
      }
      return category.categoryName();
    } catch (RestClientResponseException ex) {
      if (ex.getStatusCode().value() == 404) {
        throw new Rejected(CATEGORY_UNAVAILABLE, ex);
      }
      throw new Rejected(REFERENCE_SERVICE_UNAVAILABLE, ex);
    } catch (RestClientException ex) {
      throw new Rejected(REFERENCE_SERVICE_UNAVAILABLE, ex);
    }
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record Envelope<T>(T data) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record SellerShop(String sellerRole, Shop data) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record Shop(UUID shopUuid, String shopName, String shopStatus) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record Category(UUID categoryUuid, String categoryName, String status) {}
}
