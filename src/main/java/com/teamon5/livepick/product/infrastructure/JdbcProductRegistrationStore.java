package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.application.ProductRegistrationStore;
import com.teamon5.livepick.product.domain.ProductRegistration;
import java.security.MessageDigest;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

public class JdbcProductRegistrationStore implements ProductRegistrationStore {
  private static final String FIND_REGISTRATION = """
      SELECT product_uuid, registration_fingerprint
      FROM product
      WHERE shop_uuid = ? AND registered_by = ? AND registration_request_key = ?
      """;

  private final JdbcTemplate jdbc;
  private final ProductRegistrationReferences references;

  JdbcProductRegistrationStore(JdbcTemplate jdbc, ProductRegistrationReferences references) {
    this.jdbc = jdbc;
    this.references = references;
  }

  @Override
  @Transactional
  public UUID register(
      UUID sellerId, UUID shopId, String requestKey, byte[] fingerprint,
      UUID productId, ProductRegistration product) {
    String shopName = references.authorizedShopName(sellerId, shopId);
    List<Registration> existing = findRegistration(FIND_REGISTRATION, shopId, sellerId, requestKey);
    if (!existing.isEmpty()) {
      return existing.get(0).replay(fingerprint);
    }
    String categoryName = references.activeCategoryName(product.categoryId());

    try {
      jdbc.update("""
          INSERT INTO product (
            shop_uuid, registered_by, registration_request_key, registration_fingerprint,
            product_uuid, category_id, product_name, detail_content,
            regular_price, sale_price, product_status, is_displayed
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)
          """, shopId.toString(), sellerId.toString(), requestKey, fingerprint, productId.toString(),
          product.categoryId().toString(), product.name(), product.description(),
          product.regularPrice(), product.salePrice(), product.saleStatus().name());
    } catch (DuplicateKeyException ex) {
      // A locking read sees the committed winner even under MySQL REPEATABLE READ.
      List<Registration> winner =
          findRegistration(FIND_REGISTRATION + "FOR SHARE", shopId, sellerId, requestKey);
      if (winner.isEmpty()) {
        throw ex;
      }
      return winner.get(0).replay(fingerprint);
    }

    int listRows = jdbc.update("""
        INSERT INTO product_list_read (
          product_id, product_uuid, shop_uuid, shop_name, category_id, category_name,
          product_name, product_status, is_displayed, min_price, max_price
        )
        SELECT p.product_id, p.product_uuid, p.shop_uuid, ?, p.category_id, ?,
               p.product_name, p.product_status, p.is_displayed,
               COALESCE(p.sale_price, p.regular_price), COALESCE(p.sale_price, p.regular_price)
        FROM product p
        WHERE p.product_uuid = ?
        """, shopName, categoryName, productId.toString());
    if (listRows != 1) {
      throw new IllegalStateException("등록 상품을 목록에 반영하지 못했습니다.");
    }
    return productId;
  }

  private List<Registration> findRegistration(String sql, UUID shopId, UUID sellerId, String key) {
    return jdbc.query(sql, (rs, row) -> new Registration(
        UUID.fromString(rs.getString("product_uuid")), rs.getBytes("registration_fingerprint")),
        shopId.toString(), sellerId.toString(), key);
  }

  private record Registration(UUID productId, byte[] fingerprint) {
    UUID replay(byte[] requestFingerprint) {
      if (!MessageDigest.isEqual(fingerprint, requestFingerprint)) {
        throw new Rejected(Failure.REQUEST_KEY_REUSED);
      }
      return productId;
    }
  }
}
