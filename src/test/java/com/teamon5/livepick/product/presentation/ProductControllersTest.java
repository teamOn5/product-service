package com.teamon5.livepick.product.presentation;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamon5.livepick.product.application.ManageProducts;
import com.teamon5.livepick.product.application.RegisterProduct;
import com.teamon5.livepick.product.domain.ProductRegistration.SaleStatus;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Page;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Query;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Sort;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ProductControllersTest {

  @Test
  void 공개_검색은_조건과_페이지를_전달한다() throws Exception {
    ManageProducts products = mock(ManageProducts.class);
    UUID category = UUID.randomUUID();
    var query = new Query(1, 5, "티셔츠", category, SaleStatus.ON_SALE, 100L, 500L, Sort.PRICE_ASC);
    when(products.listPublic(query)).thenReturn(new Page(List.of(), 1, 5, 11));
    var mvc = MockMvcBuilders.standaloneSetup(new PublicProductController(products)).build();

    mvc.perform(get("/api/v1/products").param("page", "1").param("size", "5")
            .param("keyword", "티셔츠").param("categoryUuid", category.toString())
            .param("status", "ON_SALE").param("minPrice", "100").param("maxPrice", "500")
            .param("sort", "PRICE_ASC"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(11))
        .andExpect(jsonPath("$.totalPages").value(3));
  }

  @Test
  void 최소가가_최대가보다_높으면_검색하지_않는다() throws Exception {
    ManageProducts products = mock(ManageProducts.class);
    var mvc = MockMvcBuilders.standaloneSetup(new PublicProductController(products)).build();

    mvc.perform(get("/api/v1/products").param("minPrice", "10").param("maxPrice", "5"))
        .andExpect(status().isBadRequest());
    verifyNoInteractions(products);
  }

  @Test
  void 판매자_UUID가_없으면_상품을_조회하지_않는다() throws Exception {
    ManageProducts products = mock(ManageProducts.class);
    var controller = new SellerProductController(mock(RegisterProduct.class), products);
    var mvc = MockMvcBuilders.standaloneSetup(controller).build();

    mvc.perform(get("/api/v1/seller/shops/{shopUuid}/products", UUID.randomUUID()))
        .andExpect(status().isUnauthorized());
    verifyNoInteractions(products);
  }
}
