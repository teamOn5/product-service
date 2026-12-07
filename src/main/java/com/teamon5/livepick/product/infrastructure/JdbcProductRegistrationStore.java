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
      WHERE shop_id = ? AND registered_by = ? AND registration_request_key = ?
      """;

  private final JdbcTemplate jdbc;

  public JdbcProductRegistrationStore(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional
  public UUID register(
      UUID sellerId, UUID shopId, String requestKey, byte[] fingerprint,
      UUID productId, ProductRegistration product) {
    long shopKey = authorizedShop(sellerId, shopId);
    List<Registration> existing = findRegistration(FIND_REGISTRATION, shopKey, sellerId, requestKey);
    if (!existing.isEmpty()) {
      return existing.get(0).replay(fingerprint);
    }
    boolean categoryAvailable = Boolean.TRUE.equals(jdbc.queryForObject("""
        SELECT EXISTS (
          SELECT 1 FROM product_category WHERE category_id = ? AND is_active = 1
        )
        """, Boolean.class, product.categoryId().toString()));
    if (!categoryAvailable) {
      throw new Rejected(Failure.CATEGORY_UNAVAILABLE);
    }

    try {
      jdbc.update("""
          INSERT INTO product (
            shop_id, registered_by, registration_request_key, registration_fingerprint,
            product_uuid, category_id, product_name, detail_content,
            regular_price, sale_price, product_status, is_displayed
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)
          """, shopKey, sellerId.toString(), requestKey, fingerprint, productId.toString(),
          product.categoryId().toString(), product.name(), product.description(),
          product.regularPrice(), product.salePrice(), product.saleStatus().name());
    } catch (DuplicateKeyException ex) {
      // A locking read sees the committed winner even under MySQL REPEATABLE READ.
      List<Registration> winner =
          findRegistration(FIND_REGISTRATION + "FOR SHARE", shopKey, sellerId, requestKey);
      if (winner.isEmpty()) {
        throw ex;
      }
      return winner.get(0).replay(fingerprint);
    }

    int listRows = jdbc.update("""
        INSERT INTO product_list_read (
          product_id, product_uuid, shop_id, shop_name, category_id, category_name,
          product_name, product_status, is_displayed, min_price, max_price
        )
        SELECT p.product_id, p.product_uuid, p.shop_id, s.shop_name, p.category_id, c.category_name,
               p.product_name, p.product_status, p.is_displayed,
               COALESCE(p.sale_price, p.regular_price), COALESCE(p.sale_price, p.regular_price)
        FROM product p
        JOIN shop s ON s.shop_id = p.shop_id
        JOIN product_category c ON c.category_id = p.category_id
        WHERE p.product_uuid = ?
        """, productId.toString());
    if (listRows != 1) {
      throw new IllegalStateException("등록 상품을 목록에 반영하지 못했습니다.");
    }
    return productId;
  }

  private List<Registration> findRegistration(String sql, long shopKey, UUID sellerId, String key) {
    return jdbc.query(sql, (rs, row) -> new Registration(
        UUID.fromString(rs.getString("product_uuid")), rs.getBytes("registration_fingerprint")),
        shopKey, sellerId.toString(), key);
  }

  private long authorizedShop(UUID sellerId, UUID shopId) {
    List<Long> shops = jdbc.query("""
        SELECT s.shop_id
        FROM shop s
        WHERE s.shop_uuid = ? AND s.shop_status = 'ACTIVE' AND s.deleted_at IS NULL
          AND EXISTS (
            SELECT 1 FROM shop_admin a
            WHERE a.shop_id = s.shop_id AND a.user_uuid = ? AND a.admin_role = 'OWNER'
              AND a.admin_status = 'ACTIVE' AND a.deleted_at IS NULL
          )
        """, (rs, row) -> rs.getLong("shop_id"), shopId.toString(), sellerId.toString());
    if (shops.isEmpty()) {
      throw new Rejected(Failure.SHOP_ACCESS_DENIED);
    }
    if (shops.size() != 1) {
      throw new IllegalStateException("쇼핑몰 공개 식별자가 중복되었습니다.");
    }
    return shops.get(0);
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
