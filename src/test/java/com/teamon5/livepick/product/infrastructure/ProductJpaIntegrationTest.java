package com.teamon5.livepick.product.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teamon5.livepick.product.application.ManageProducts;
import com.teamon5.livepick.product.application.ManageProducts.Patch;
import com.teamon5.livepick.product.application.ManageProducts.Rejected;
import com.teamon5.livepick.product.application.ProductCatalog;
import com.teamon5.livepick.product.application.ProductCatalog.ProductNotFound;
import com.teamon5.livepick.product.application.ProductCatalog.Query;
import com.teamon5.livepick.product.application.ProductCatalog.Sort;
import com.teamon5.livepick.product.application.ProductContents;
import com.teamon5.livepick.product.application.ProductContents.Image;
import com.teamon5.livepick.product.application.ProductContents.Option;
import com.teamon5.livepick.product.application.ProductContents.Selection;
import com.teamon5.livepick.product.domain.ProductRegistration;
import com.teamon5.livepick.product.domain.ProductRegistration.SaleStatus;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "PRODUCT_JPA_INTEGRATION_TEST", matches = "true")
class ProductJpaIntegrationTest {

  private static final UUID SELLER = UUID.randomUUID();
  private static final UUID SHOP = UUID.randomUUID();
  private static final UUID CATEGORY = UUID.randomUUID();
  private static HttpServer referenceServer;

  @LocalServerPort private int port;
  @Autowired private ManageProducts manageProducts;
  @Autowired private ProductCatalog catalog;
  @Autowired private ProductListReadRepository productList;
  @Autowired private ProductDetailReadRepository productDetails;
  @Autowired private ProductRepository products;
  @DynamicPropertySource
  static void referenceUrls(DynamicPropertyRegistry properties) throws IOException {
    referenceServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    referenceServer.createContext("/api/v1/seller/shop/" + SHOP, request -> {
      if (!SELLER.toString().equals(request.getRequestHeaders().getFirst("X-User-UUID"))) {
        respond(request, 403, "{}");
        return;
      }
      respond(request, 200, """
          {"data":{"sellerRole":"OWNER","data":{"shopUuid":"%s","shopName":"쇼핑몰","shopStatus":"ACTIVE"}}}
          """.formatted(SHOP));
    });
    referenceServer.createContext("/api/v1/categories/" + CATEGORY, request ->
        respond(request, 200, """
            {"data":{"categoryUuid":"%s","categoryName":"카테고리","status":"ACTIVE"}}
            """.formatted(CATEGORY)));
    referenceServer.start();
    String baseUrl = "http://127.0.0.1:" + referenceServer.getAddress().getPort();
    properties.add("livepick.product.registration.shop-base-url", () -> baseUrl);
    properties.add("livepick.product.registration.category-base-url", () -> baseUrl);
  }

  @AfterAll
  static void stopReferences() {
    if (referenceServer != null) {
      referenceServer.stop(0);
    }
  }

  private static void respond(HttpExchange request, int status, String json) throws IOException {
    byte[] body = json.getBytes(StandardCharsets.UTF_8);
    try (request) {
      request.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
      request.sendResponseHeaders(status, body.length);
      request.getResponseBody().write(body);
    }
  }

  @Test
  void OpenAPI에_공개_및_판매자_상품_기능이_포함된다() throws Exception {
    var request = HttpRequest.newBuilder(
        URI.create("http://127.0.0.1:" + port + "/api/product/v3/api-docs")).build();
    var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    assertThat(response.statusCode()).isEqualTo(200);
    var document = JsonMapper.builder().build().readTree(response.body());
    var paths = document.path("paths");
    assertThat(paths.path("/api/v1/products").path("get").path("summary").asText())
        .isEqualTo("공개 상품 목록 검색");
    assertThat(paths.path("/api/v1/products/{productUuid}").has("get")).isTrue();
    var sellerList = paths.path("/api/v1/seller/shops/{shopUuid}/products");
    assertThat(sellerList.has("get") && sellerList.has("post")).isTrue();
    var sellerDetail = paths.path("/api/v1/seller/shops/{shopUuid}/products/{productUuid}");
    assertThat(sellerDetail.has("get") && sellerDetail.has("patch") && sellerDetail.has("delete"))
        .isTrue();
    assertThat(paths.has("/api/product/shops/{shopUuid}/products")).isFalse();
    assertThat(document.path("components").path("securitySchemes").path("accessToken")
        .path("scheme").asText()).isEqualTo("bearer");
    assertThat(sellerList.path("post").path("security").get(0).has("accessToken")).isTrue();
    assertThat(sellerList.path("post").path("requestBody").path("content").path("application/json")
        .path("schema").path("$ref").asText()).endsWith("/ProductCreateRequest");
    assertThat(sellerDetail.path("patch").path("requestBody").path("content")
        .path("application/json").path("schema").path("$ref").asText())
        .endsWith("/ProductUpdateRequest");
    assertThat(sellerList.path("post").path("parameters").toString())
        .doesNotContain("X-Account-Id", "Idempotency-Key");
  }

  @Test
  void 등록_검색_수정_삭제가_MySQL에서_동작한다() {
    UUID seller = SELLER;
    UUID shop = SHOP;
    UUID category = CATEGORY;

    String name = "티셔츠 50%_!";
    var request =
        new ProductRegistration(category, name, "요약", "상세", 500L, 250L, SaleStatus.ON_SALE);
    var contents = registrationContents(List.of(
        new Option(null, List.of(new Selection("색상", "빨강")), 25, 3),
        new Option(null, List.of(new Selection("색상", "파랑")), 75, 5)));
    var basic = registrationContents(List.of(new Option(null, List.of(), 0, 1)));
    assertThatThrownBy(() -> manageProducts.createProduct(UUID.randomUUID(), shop, request, contents))
        .isInstanceOf(Rejected.class)
        .hasMessage("SHOP_ACCESS_DENIED");
    UUID first = manageProducts.createProduct(seller, shop, request, contents);
    UUID second = manageProducts.createProduct(seller, shop,
        new ProductRegistration(category, name + " 둘", "상세", 500L, 150L, SaleStatus.ON_SALE), basic);
    UUID unmatched = manageProducts.createProduct(seller, shop,
        new ProductRegistration(category, "티셔츠 50XX!", "상세", 500L, 180L, SaleStatus.ON_SALE), basic);
    assertThat(unmatched).isNotEqualTo(first);
    var registered = manageProducts.getSeller(seller, shop, first).product();
    assertThat(registered.sellerId()).isEqualTo(seller);
    assertThat(registered.contents().representativeImage().imageUrl()).endsWith("main.webp");
    assertThat(registered.contents().images()).hasSize(1);
    assertThat(registered.contents().detailImages()).hasSize(1);
    assertThat(registered.contents().options()).extracting(Option::stockQuantity).containsExactly(3, 5);
    var query = new Query(0, 1, "50%_!", category, SaleStatus.ON_SALE, 100L, 300L, Sort.PRICE_ASC);
    var result = catalog.listPublic(query);
    assertThat(result.totalElements()).isEqualTo(2);
    assertThat(result.content().get(0).productUuid()).isEqualTo(second);

    long productId = products.findByShopUuidAndProductUuidAndDeletedAtIsNull(shop, first)
        .orElseThrow().getProductId();
    assertThat(catalog.getPublic(first).productDescription()).isEqualTo("요약");
    assertThat(catalog.getPublic(first).detailContent()).isEqualTo("상세");
    var original = registered.contents().options();
    var firstOption = original.get(0);
    var replacement = new ProductContents(
        new Image(null, "https://images.example/replacement.png", "image/png", 100L), List.of(),
        null, List.of(new Option(firstOption.combinationUuid(), firstOption.values(), 25, 9),
            original.get(1)));
    var changed = manageProducts.update(seller, shop, first,
        new Patch(null, "수정 상품", "수정 요약", "수정 상세", null, 200L, false, null), replacement);
    assertThat(changed.product().salePrice()).isEqualTo(200L);
    var projection = productList.findById(productId).orElseThrow();
    assertThat(projection.getMinPrice()).isEqualTo(225L);
    assertThat(projection.getMaxPrice()).isEqualTo(275L);
    assertThat(catalog.getPublic(first).detailContent()).isEqualTo("수정 상세");
    assertThat(changed.product().contents().representativeImage().imageUrl()).endsWith("replacement.png");
    assertThat(changed.product().contents().images()).isEmpty();
    assertThat(changed.product().contents().detailImages()).hasSize(1);
    assertThat(changed.product().contents().options().get(0).combinationUuid())
        .isEqualTo(firstOption.combinationUuid());
    assertThat(changed.product().contents().options().get(0).stockQuantity()).isEqualTo(9);
    var matching = catalog.listPublic(
        new Query(0, 20, "수정", category, SaleStatus.ON_SALE, 260L, 280L, Sort.PRICE_ASC));
    assertThat(matching.content()).extracting(ProductCatalog.Summary::productUuid).containsExactly(first);

    manageProducts.delete(seller, shop, first);
    assertThat(productList.findById(productId)).isEmpty();
    assertThat(productDetails.findById(productId)).isEmpty();
    assertThatThrownBy(() -> catalog.getPublic(first)).isInstanceOf(ProductNotFound.class);
  }

  @Test
  void 판매자_v1_등록은_Gateway_사용자_헤더만_받고_매번_새_상품을_만든다() throws Exception {
    String origin = "http://127.0.0.1:" + port;
    String body = """
        {"categoryId":"%s","productName":"신규 상품","detailContent":"상세",
         "regularPrice":500,"saleStatus":"ON_SALE",
         "representativeImage":{"imageUrl":"https://images.example/main.webp",
                                "contentType":"image/webp","sizeBytes":100},
         "options":[{"values":[],"stockQuantity":2}]}
        """.formatted(CATEGORY);
    var request = HttpRequest.newBuilder(URI.create(origin
            + "/api/v1/seller/shops/" + SHOP + "/products"))
        .header("Content-Type", "application/json")
        .header("X-Account-Id", SELLER.toString())
        .POST(HttpRequest.BodyPublishers.ofString(body))
        .build();
    var client = HttpClient.newHttpClient();
    var first = client.send(request, HttpResponse.BodyHandlers.ofString());
    var second = client.send(request, HttpResponse.BodyHandlers.ofString());
    assertThat(first.statusCode()).isEqualTo(201);
    assertThat(second.statusCode()).isEqualTo(201);
    assertThat(first.body()).isNotEqualTo(second.body());

    var legacy = HttpRequest.newBuilder(
        URI.create(origin + "/api/product/shops/" + SHOP + "/products")).build();
    assertThat(client.send(legacy, HttpResponse.BodyHandlers.discarding()).statusCode())
        .isEqualTo(404);
  }

  private static ProductContents registrationContents(List<Option> options) {
    return new ProductContents(
        new Image(null, "https://images.example/main.webp", "image/webp", 100L),
        List.of(new Image(null, "https://images.example/product.jpg", "image/jpeg", 100L)),
        List.of(new Image(null, "https://images.example/detail.png", "image/png", 100L)), options);
  }
}
