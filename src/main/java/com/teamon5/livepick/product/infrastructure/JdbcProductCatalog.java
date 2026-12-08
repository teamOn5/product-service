package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.domain.ProductRegistration;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

public class JdbcProductCatalog {

  private static final String FROM = " FROM product WHERE deleted_at IS NULL";
  private static final String SUMMARY = """
      SELECT product_uuid, shop_uuid, category_id, product_name, regular_price, sale_price,
             product_status, is_displayed
      """;
  private static final String SCOPED =
      " WHERE shop_uuid = :shop AND product_uuid = :product AND deleted_at IS NULL";
  private static final String PUBLIC_ONLY = " AND is_displayed = 1 AND product_status <> 'DRAFT'";
  private static final String PRICE = "COALESCE(sale_price, regular_price)";
  private final NamedParameterJdbcTemplate jdbc;

  public JdbcProductCatalog(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public Page list(UUID shop, boolean publicOnly, Query query) {
    StringBuilder where = new StringBuilder(FROM);
    var params = new MapSqlParameterSource("size", query.size())
        .addValue("offset", (long) query.page() * query.size());
    if (publicOnly) {
      where.append(PUBLIC_ONLY);
    }
    addFilter(where, params, "shop_uuid = :shop", "shop", shop == null ? null : shop.toString());
    if (query.keyword() != null && !query.keyword().isBlank()) {
      String keyword = query.keyword().strip().replace("!", "!!")
          .replace("%", "!%").replace("_", "!_");
      addFilter(where, params, "product_name LIKE :keyword ESCAPE '!'", "keyword",
          "%" + keyword + "%");
    }
    addFilter(where, params, "category_id = :category", "category",
        query.category() == null ? null : query.category().toString());
    addFilter(where, params, "product_status = :status", "status",
        query.status() == null ? null : query.status().name());
    addFilter(where, params, PRICE + " >= :minPrice", "minPrice", query.minPrice());
    addFilter(where, params, PRICE + " <= :maxPrice", "maxPrice", query.maxPrice());
    long total = jdbc.queryForObject("SELECT COUNT(*)" + where, params, Long.class);
    List<Summary> content = jdbc.query(
        SUMMARY + where + " ORDER BY " + query.sort().orderBy + " LIMIT :size OFFSET :offset",
        params, (rs, row) -> summary(rs));
    return new Page(content, query.page(), query.size(), total);
  }

  public Detail find(UUID shop, UUID product, boolean publicOnly, boolean lock) {
    StringBuilder sql = new StringBuilder(SUMMARY.stripTrailing())
        .append(", detail_content").append(FROM).append(" AND product_uuid = :product");
    var params = new MapSqlParameterSource("product", product.toString());
    addFilter(sql, params, "shop_uuid = :shop", "shop", shop == null ? null : shop.toString());
    if (publicOnly) {
      sql.append(PUBLIC_ONLY);
    }
    if (lock) {
      sql.append(" FOR UPDATE");
    }
    return jdbc.query(sql.toString(), params,
        (rs, row) -> new Detail(summary(rs), rs.getString("detail_content")))
        .stream().findFirst().orElse(null);
  }

  public void update(
      UUID shop, UUID product, ProductRegistration data, String categoryName, boolean updatePrice) {
    var params = scope(shop, product)
        .addValue("category", data.categoryId().toString())
        .addValue("categoryName", categoryName)
        .addValue("name", data.name())
        .addValue("description", data.description())
        .addValue("regularPrice", data.regularPrice())
        .addValue("salePrice", data.salePrice())
        .addValue("price", data.effectiveSalePrice())
        .addValue("status", data.saleStatus().name());
    jdbc.update("""
        UPDATE product SET category_id = :category, product_name = :name,
          detail_content = :description, regular_price = :regularPrice, sale_price = :salePrice,
          product_status = :status
        """ + SCOPED, params);
    jdbc.update("""
        UPDATE product_list_read SET category_id = :category,
          category_name = COALESCE(:categoryName, category_name),
          product_name = :name, product_status = :status
        """ + (updatePrice ? ", min_price = :price, max_price = :price" : "")
        + " WHERE shop_uuid = :shop AND product_uuid = :product", params);
  }

  public void delete(UUID shop, UUID product) {
    var params = scope(shop, product);
    jdbc.update("UPDATE product SET deleted_at = CURRENT_TIMESTAMP, is_displayed = 0"
        + SCOPED, params);
    jdbc.update("DELETE FROM product_list_read WHERE shop_uuid = :shop AND product_uuid = :product",
        params);
  }

  private static MapSqlParameterSource scope(UUID shop, UUID product) {
    return new MapSqlParameterSource(Map.of("shop", shop.toString(), "product", product.toString()));
  }

  private static void addFilter(
      StringBuilder sql, MapSqlParameterSource params, String predicate, String key, Object value) {
    if (value != null) {
      sql.append(" AND ").append(predicate);
      params.addValue(key, value);
    }
  }

  private static Summary summary(ResultSet rs) throws SQLException {
    return new Summary(UUID.fromString(rs.getString("product_uuid")),
        UUID.fromString(rs.getString("shop_uuid")), UUID.fromString(rs.getString("category_id")),
        rs.getString("product_name"), rs.getLong("regular_price"),
        rs.getObject("sale_price", Long.class), rs.getString("product_status"),
        rs.getBoolean("is_displayed"));
  }

  public enum Sort {
    NEWEST("created_at DESC, product_id DESC"),
    PRICE_ASC(PRICE + " ASC, product_id DESC"),
    PRICE_DESC(PRICE + " DESC, product_id DESC"),
    NAME_ASC("product_name ASC, product_id DESC");

    private final String orderBy;

    Sort(String orderBy) {
      this.orderBy = orderBy;
    }
  }

  public record Query(int page, int size, String keyword, UUID category,
                      ProductRegistration.SaleStatus status, Long minPrice, Long maxPrice,
                      Sort sort) {}

  public record Summary(UUID productUuid, UUID shopUuid, UUID categoryUuid, String productName,
                        long regularPrice, Long salePrice, String saleStatus, boolean displayed) {}

  public record Detail(Summary product, String productDescription) {}

  public record Page(List<Summary> content, int page, int size, long totalElements) {}
}
