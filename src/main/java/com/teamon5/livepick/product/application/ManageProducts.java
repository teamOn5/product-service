package com.teamon5.livepick.product.application;

import static com.teamon5.livepick.product.application.ManageProducts.Failure.CATEGORY_UNAVAILABLE;
import static com.teamon5.livepick.product.application.ManageProducts.Failure.REFERENCE_SERVICE_UNAVAILABLE;
import static com.teamon5.livepick.product.application.ManageProducts.Failure.SHOP_ACCESS_DENIED;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.teamon5.livepick.product.application.ProductCatalog.Detail;
import com.teamon5.livepick.product.application.ProductCatalog.Page;
import com.teamon5.livepick.product.application.ProductCatalog.ProductNotFound;
import com.teamon5.livepick.product.application.ProductCatalog.Query;
import com.teamon5.livepick.product.domain.ProductRegistration;
import com.teamon5.livepick.product.domain.models.ProductDetailReadEntity;
import com.teamon5.livepick.product.domain.models.ProductEntity;
import com.teamon5.livepick.product.domain.models.ProductListReadEntity;
import com.teamon5.livepick.product.domain.models.ProductOptionReadEntity;
import com.teamon5.livepick.product.infrastructure.ProductDetailReadRepository;
import com.teamon5.livepick.product.infrastructure.ProductListReadRepository;
import com.teamon5.livepick.product.infrastructure.ProductOptionCombinationRepository;
import com.teamon5.livepick.product.infrastructure.ProductOptionReadRepository;
import com.teamon5.livepick.product.infrastructure.ProductRepository;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;
import java.util.ArrayList;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ManageProducts {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final ProductCatalog catalog;
  private final ProductRepository products;
  private final ProductListReadRepository productList;
  private final ProductDetailReadRepository productDetails;
  private final ProductOptionCombinationRepository options;
  private final ProductOptionReadRepository optionReads;
  private final ProductContentsStore contents;
  private final RestClient referenceClient;
  private final String shopBaseUrl;
  private final String categoryBaseUrl;

  public ManageProducts(ProductCatalog catalog, ProductRepository products,
      ProductListReadRepository productList, ProductDetailReadRepository productDetails,
      ProductOptionCombinationRepository options, ProductOptionReadRepository optionReads,
      ProductContentsStore contents,
      @Value("${livepick.product.registration.shop-base-url}") String shopBaseUrl,
      @Value("${livepick.product.registration.category-base-url}") String categoryBaseUrl) {
    this.catalog = catalog;
    this.products = products;
    this.productList = productList;
    this.productDetails = productDetails;
    this.options = options;
    this.optionReads = optionReads;
    this.contents = contents;
    this.shopBaseUrl = shopBaseUrl;
    this.categoryBaseUrl = categoryBaseUrl;
    var requestFactory = new JdkClientHttpRequestFactory(
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
    requestFactory.setReadTimeout(Duration.ofSeconds(3));
    referenceClient = RestClient.builder().requestFactory(requestFactory).build();
  }

  @Transactional
  public UUID createProduct(UUID sellerId, UUID shopId, ProductRegistration product,
      ProductContents input) {
    if (product.saleStatus() == ProductRegistration.SaleStatus.DRAFT) {
      throw new IllegalArgumentException("판매 상태를 선택해 주세요.");
    }
    if (input.representativeImage() == null || input.options() == null || input.options().isEmpty()) {
      throw new IllegalArgumentException("대표 이미지와 옵션별 재고를 입력해 주세요.");
    }
    if (input.options().stream().anyMatch(option -> option.combinationUuid() != null)) {
      throw new IllegalArgumentException("상품 등록 시 기존 옵션 UUID를 지정할 수 없습니다.");
    }
    String shopName = authorizedShopName(sellerId, shopId);
    String categoryName = activeCategoryName(product.categoryId());
    var saved = products.save(ProductEntity.register(UUID.randomUUID(), shopId, sellerId, product));
    contents.update(saved.getProductId(), input, sellerId);
    refreshViews(saved, shopName, categoryName, contents.get(saved.getProductId()));
    return saved.getProductUuid();
  }

  @Transactional(readOnly = true)
  public Page listSeller(UUID seller, UUID shop, Query query) {
    authorizedShopName(seller, shop);
    return catalog.listSeller(shop, query);
  }

  @Transactional(readOnly = true)
  public Detail getSeller(UUID seller, UUID shop, UUID product) {
    authorizedShopName(seller, shop);
    return products.findByShopUuidAndProductUuidAndDeletedAtIsNull(shop, product)
        .map(catalog::detail).orElseThrow(ProductNotFound::new);
  }

  @Transactional
  public Detail update(UUID seller, UUID shop, UUID product, Patch patch, ProductContents input) {
    String shopName = authorizedShopName(seller, shop);
    String categoryName = patch.categoryUuid() == null ? null
        : activeCategoryName(patch.categoryUuid());
    ProductEntity current = lockProduct(shop, product);
    if (input.options() != null) {
      requireCreator(current, seller);
    }
    Long salePrice = patch.clearSalePrice() ? null : orCurrent(patch.salePrice(), current.getSalePrice());
    if (patch.clearSalePrice() && patch.salePrice() != null) {
      throw new IllegalArgumentException("할인가 설정과 해제를 동시에 요청할 수 없습니다.");
    }
    if (patch.saleStatus() == ProductRegistration.SaleStatus.DRAFT) {
      throw new IllegalArgumentException("판매 상태를 선택해 주세요.");
    }
    var saleStatus = patch.saleStatus() != null ? patch.saleStatus()
        : ProductRegistration.SaleStatus.valueOf(current.getProductStatus());
    var updated = new ProductRegistration(orCurrent(patch.categoryUuid(), current.getCategoryId()),
        orCurrent(patch.productName(), current.getProductName()),
        orCurrent(patch.productDescription(), current.getProductDescription()),
        orCurrent(patch.detailContent(), current.getDetailContent()),
        orCurrent(patch.regularPrice(), current.getRegularPrice()), salePrice, saleStatus);
    current.update(updated);
    contents.update(current.getProductId(), input, seller);
    ProductContents snapshot = contents.get(current.getProductId());
    refreshViews(current, shopName, categoryName, snapshot);
    return Detail.from(current, snapshot);
  }

  void refreshViews(ProductEntity product, String shopName, String categoryName,
      ProductContents snapshot) {
    long id = product.getProductId();
    long base = product.getSalePrice() == null ? product.getRegularPrice() : product.getSalePrice();
    int stock;
    long minPrice;
    long maxPrice;
    try {
      var prices = snapshot.options().stream()
          .mapToLong(option -> Math.addExact(base, option.additionalPrice())).summaryStatistics();
      minPrice = prices.getCount() == 0 ? base : prices.getMin();
      maxPrice = prices.getCount() == 0 ? base : prices.getMax();
      stock = snapshot.options().stream().mapToInt(ProductContents.Option::stockQuantity)
          .reduce(0, Math::addExact);
      for (var option : snapshot.options()) {
        Math.addExact(product.getRegularPrice(), option.additionalPrice());
      }
    } catch (ArithmeticException ex) {
      throw new IllegalArgumentException("옵션 포함 가격 또는 전체 재고가 저장 범위를 초과했습니다.", ex);
    }
    String representativeUrl = snapshot.representativeImage() == null
        ? null : snapshot.representativeImage().imageUrl();
    var list = productList.findById(id).orElseGet(
        () -> productList.save(ProductListReadEntity.fromRegistration(product, shopName, categoryName)));
    list.sync(product, categoryName, minPrice, maxPrice);
    list.changeRepresentativeImage(representativeUrl);

    var detail = productDetails.findById(id).orElseGet(
        () -> productDetails.save(ProductDetailReadEntity.fromRegistration(product, shopName)));
    detail.sync(product);
    var imageRows = new ArrayList<ImageProjection>();
    if (snapshot.representativeImage() != null) {
      imageRows.add(new ImageProjection("PRODUCT", true, snapshot.representativeImage()));
    }
    snapshot.images().forEach(image -> imageRows.add(new ImageProjection("PRODUCT", false, image)));
    snapshot.detailImages().forEach(image -> imageRows.add(new ImageProjection("DETAIL", false, image)));
    detail.updateContents(representativeUrl, JSON.writeValueAsString(imageRows),
        JSON.writeValueAsString(snapshot.options()), stock);

    var byUuid = snapshot.options().stream().collect(Collectors.toMap(
        ProductContents.Option::combinationUuid, Function.identity()));
    var existing = optionReads.findByProductId(id).stream().collect(Collectors.toMap(
        ProductOptionReadEntity::getCombinationUuid, Function.identity()));
    for (var combination : options.findByProductId(id)) {
      var info = byUuid.get(combination.getCombinationUuid());
      if (info == null) {
        continue;
      }
      var row = existing.remove(combination.getCombinationUuid());
      if (row == null) {
        row = ProductOptionReadEntity.fromProduct(product, combination);
        row.refresh(product, combination, JSON.writeValueAsString(info.values()),
            representativeUrl, info.stockQuantity());
        optionReads.save(row);
      } else {
        row.refresh(product, combination, JSON.writeValueAsString(info.values()),
            representativeUrl, info.stockQuantity());
      }
    }
    optionReads.deleteAll(existing.values());
  }

  private record ImageProjection(String type, boolean representative, ProductContents.Image image) {}

  @Transactional
  public void delete(UUID seller, UUID shop, UUID product) {
    authorizedShopName(seller, shop);
    ProductEntity current = lockProduct(shop, product);
    current.delete();
    contents.delete(current.getProductId());
    productList.deleteById(current.getProductId());
    productDetails.deleteById(current.getProductId());
    optionReads.deleteByProductId(current.getProductId());
  }

  ProductEntity lockProduct(UUID shop, UUID product) {
    return products.findForUpdateByShopUuidAndProductUuidAndDeletedAtIsNull(shop, product)
        .orElseThrow(ProductNotFound::new);
  }

  static void requireCreator(ProductEntity product, UUID accountId) {
    if (!accountId.equals(product.getSellerUuid())) {
      throw new Rejected(SHOP_ACCESS_DENIED);
    }
  }

  private static <T> T orCurrent(T value, T current) {
    return value == null ? current : value;
  }

  String authorizedShopName(UUID sellerId, UUID shopId) {
    try {
      var response = referenceClient.get()
          .uri(referenceUrl(shopBaseUrl, "/api/v1/seller/shop/{shopUuid}"), shopId)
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

  private String activeCategoryName(UUID categoryId) {
    try {
      var response = referenceClient.get()
          .uri(referenceUrl(categoryBaseUrl, "/api/v1/categories/{categoryUuid}"), categoryId)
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

  private static String referenceUrl(String baseUrl, String path) {
    if (baseUrl.isBlank()) {
      throw new Rejected(REFERENCE_SERVICE_UNAVAILABLE);
    }
    return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) + path
        : baseUrl + path;
  }

  public enum Failure {
    SHOP_ACCESS_DENIED, CATEGORY_UNAVAILABLE, REFERENCE_SERVICE_UNAVAILABLE
  }

  public static final class Rejected extends RuntimeException {

    private final Failure reason;

    private Rejected(Failure reason) {
      this(reason, null);
    }

    private Rejected(Failure reason, Throwable cause) {
      super(reason.name(), cause);
      this.reason = reason;
    }

    public Failure reason() {
      return reason;
    }
  }

  public record Patch(UUID categoryUuid, String productName, String productDescription,
                      String detailContent,
                      Long regularPrice, Long salePrice, boolean clearSalePrice,
                      ProductRegistration.SaleStatus saleStatus) {}
}
