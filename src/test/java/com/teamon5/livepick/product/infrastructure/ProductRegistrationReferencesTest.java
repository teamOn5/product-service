package com.teamon5.livepick.product.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.teamon5.livepick.product.application.ProductRegistrationStore.Failure;
import com.teamon5.livepick.product.application.ProductRegistrationStore.Rejected;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ProductRegistrationReferencesTest {
  private final UUID sellerId = UUID.randomUUID();
  private final UUID shopId = UUID.randomUUID();
  private final UUID categoryId = UUID.randomUUID();
  private final RestClient.Builder shopBuilder = RestClient.builder().baseUrl("http://shop.test");
  private final RestClient.Builder categoryBuilder = RestClient.builder().baseUrl("http://category.test");
  private final MockRestServiceServer shopServer = MockRestServiceServer.bindTo(shopBuilder).build();
  private final MockRestServiceServer categoryServer =
      MockRestServiceServer.bindTo(categoryBuilder).build();
  private final ProductRegistrationReferences references =
      new ProductRegistrationReferences(shopBuilder.build(), categoryBuilder.build());

  @Test
  void resolvesAnActiveOwnedShopAndAnActiveCategory() {
    shopServer.expect(requestTo("http://shop.test/api/v1/seller/shop/" + shopId))
        .andExpect(header("X-User-UUID", sellerId.toString()))
        .andRespond(withSuccess(shopResponse("OWNER", shopId), MediaType.APPLICATION_JSON));
    categoryServer.expect(requestTo("http://category.test/api/v1/categories/" + categoryId))
        .andRespond(withSuccess("""
            {"status":200,"data":{"categoryUuid":"%s","categoryName":"Clothes","status":"ACTIVE"}}
            """.formatted(categoryId), MediaType.APPLICATION_JSON));

    assertEquals("Shop", references.authorizedShopName(sellerId, shopId));
    assertEquals("Clothes", references.activeCategoryName(categoryId));
    shopServer.verify();
    categoryServer.verify();
  }

  @Test
  void deniesStaffAndDistinguishesMissingCategoryFromServiceFailure() {
    shopServer.expect(requestTo("http://shop.test/api/v1/seller/shop/" + shopId))
        .andRespond(withSuccess(shopResponse("STAFF", shopId), MediaType.APPLICATION_JSON));
    categoryServer.expect(requestTo("http://category.test/api/v1/categories/" + categoryId))
        .andRespond(withStatus(HttpStatus.NOT_FOUND));
    categoryServer.expect(requestTo("http://category.test/api/v1/categories/" + categoryId))
        .andRespond(withStatus(HttpStatus.BAD_GATEWAY));

    assertEquals(Failure.SHOP_ACCESS_DENIED,
        assertThrows(Rejected.class, () -> references.authorizedShopName(sellerId, shopId)).reason());
    assertEquals(Failure.CATEGORY_UNAVAILABLE,
        assertThrows(Rejected.class, () -> references.activeCategoryName(categoryId)).reason());
    assertEquals(Failure.REFERENCE_SERVICE_UNAVAILABLE,
        assertThrows(Rejected.class, () -> references.activeCategoryName(categoryId)).reason());
    shopServer.verify();
    categoryServer.verify();
  }

  @Test
  void rejectsAnOwnerResponseForADifferentShop() {
    shopServer.expect(requestTo("http://shop.test/api/v1/seller/shop/" + shopId))
        .andRespond(withSuccess(shopResponse("OWNER", UUID.randomUUID()), MediaType.APPLICATION_JSON));

    assertEquals(Failure.REFERENCE_SERVICE_UNAVAILABLE,
        assertThrows(Rejected.class, () -> references.authorizedShopName(sellerId, shopId)).reason());
    shopServer.verify();
  }

  private static String shopResponse(String role, UUID id) {
    return """
        {"status":200,"data":{"sellerRole":"%s","data":{
          "shopUuid":"%s","shopName":"Shop","shopStatus":"ACTIVE","shopUrl":"shop"
        }}}
        """.formatted(role, id);
  }
}
