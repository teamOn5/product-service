package com.teamon5.livepick.product.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.teamon5.livepick.product.domain.ProductRegistration.SaleStatus;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Query;
import com.teamon5.livepick.product.infrastructure.JdbcProductCatalog.Sort;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

class JdbcProductCatalogTest {

  @Test
  void 공개_목록과_개수는_같은_필터를_사용한다() {
    var jdbc = mock(NamedParameterJdbcTemplate.class);
    UUID category = UUID.randomUUID();
    String[] countFilter = new String[1];
    when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), eq(Long.class)))
        .thenAnswer(call -> {
          String sql = call.getArgument(0);
          countFilter[0] = sql.substring("SELECT COUNT(*)".length());
          return 9L;
        });
    when(jdbc.query(anyString(), any(SqlParameterSource.class), any(RowMapper.class)))
        .thenAnswer(call -> {
          String sql = call.getArgument(0);
          SqlParameterSource params = call.getArgument(1);
          assertThat(sql).contains(countFilter[0], "deleted_at IS NULL", "is_displayed = 1",
              "product_status <> 'DRAFT'", "ORDER BY COALESCE(sale_price, regular_price) ASC",
              "LIMIT :size OFFSET :offset");
          assertThat(params.getValue("keyword")).isEqualTo("%50!%!_!!%");
          assertThat(params.getValue("category")).isEqualTo(category.toString());
          assertThat(params.getValue("status")).isEqualTo("ON_SALE");
          assertThat(params.getValue("minPrice")).isEqualTo(100L);
          assertThat(params.getValue("maxPrice")).isEqualTo(500L);
          assertThat(params.getValue("offset")).isEqualTo(5L);
          return List.of();
        });
    var catalog = new JdbcProductCatalog(jdbc);

    var result = catalog.list(null, true,
        new Query(1, 5, "50%_!", category, SaleStatus.ON_SALE, 100L, 500L, Sort.PRICE_ASC));

    assertThat(result.totalElements()).isEqualTo(9);
  }
}
