package com.teamon5.livepick.product.infrastructure;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.teamon5.livepick.product.application.port.out.ShopOwnership;
import com.teamon5.livepick.product.domain.ProductFailure;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import static com.teamon5.livepick.product.domain.ProductFailure.Kind.CATEGORY_UNAVAILABLE;
import static com.teamon5.livepick.product.domain.ProductFailure.Kind.REFERENCE_SERVICE_UNAVAILABLE;
import static com.teamon5.livepick.product.domain.ProductFailure.Kind.SHOP_ACCESS_DENIED;

@org.springframework.stereotype.Component
public class ShopClient implements ShopOwnership {

  private final RestClient referenceClient;
  private final String shopBaseUrl;
  private final String categoryBaseUrl;

  public ShopClient(
      @Value("${livepick.product.registration.shop-base-url}") String shopBaseUrl,
      @Value("${livepick.product.registration.category-base-url}") String categoryBaseUrl) {
    this.shopBaseUrl = shopBaseUrl;
    this.categoryBaseUrl = categoryBaseUrl;
    var requestFactory = new JdkClientHttpRequestFactory(
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
    requestFactory.setReadTimeout(Duration.ofSeconds(3));
    referenceClient = RestClient.builder().requestFactory(requestFactory).build();
  }

  @Override
  public String authorizedShopName(UUID sellerId, UUID shopId) {
    try {
      var response = referenceClient.get()
          .uri(referenceUrl(shopBaseUrl, "/api/v1/seller/shop/{shopUuid}"), shopId)
          .header("X-Account-Id", sellerId.toString())
          .retrieve()
          .body(new ParameterizedTypeReference<Envelope<SellerShop>>() {});
      SellerShop sellerShop = response == null ? null : response.data();
      Shop shop = sellerShop == null ? null : sellerShop.data();
      if (shop == null || !shopId.equals(shop.shopUuid())
          || sellerShop.sellerRole() == null || shop.shopStatus() == null
          || shop.shopName() == null || shop.shopName().isBlank()) {
        throw new ProductFailure(REFERENCE_SERVICE_UNAVAILABLE);
      }
      if (!"OWNER".equals(sellerShop.sellerRole()) || !"ACTIVE".equals(shop.shopStatus())) {
        throw new ProductFailure(SHOP_ACCESS_DENIED);
      }
      return shop.shopName();
    } catch (RestClientResponseException ex) {
      int status = ex.getStatusCode().value();
      if (status == 403 || status == 404 || status == 409) {
        throw new ProductFailure(SHOP_ACCESS_DENIED, ex);
      }
      throw new ProductFailure(REFERENCE_SERVICE_UNAVAILABLE, ex);
    } catch (RestClientException ex) {
      throw new ProductFailure(REFERENCE_SERVICE_UNAVAILABLE, ex);
    }
  }

  public String activeCategoryName(UUID categoryId) {
    try {
      var response = referenceClient.get()
          .uri(referenceUrl(categoryBaseUrl, "/api/v1/categories/{categoryUuid}"), categoryId)
          .retrieve()
          .body(new ParameterizedTypeReference<Envelope<Category>>() {});
      Category category = response == null ? null : response.data();
      if (category == null || !categoryId.equals(category.categoryUuid())
          || category.status() == null
          || category.categoryName() == null || category.categoryName().isBlank()) {
        throw new ProductFailure(REFERENCE_SERVICE_UNAVAILABLE);
      }
      if (!"ACTIVE".equals(category.status())) {
        throw new ProductFailure(CATEGORY_UNAVAILABLE);
      }
      return category.categoryName();
    } catch (RestClientResponseException ex) {
      if (ex.getStatusCode().value() == 404) {
        throw new ProductFailure(CATEGORY_UNAVAILABLE, ex);
      }
      throw new ProductFailure(REFERENCE_SERVICE_UNAVAILABLE, ex);
    } catch (RestClientException ex) {
      throw new ProductFailure(REFERENCE_SERVICE_UNAVAILABLE, ex);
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

  private static String referenceUrl(String baseUrl, String path) {
    if (baseUrl.isBlank()) {
      throw new ProductFailure(REFERENCE_SERVICE_UNAVAILABLE);
    }
    return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) + path
        : baseUrl + path;
  }

}
