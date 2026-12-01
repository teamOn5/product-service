package com.teamon5.livepick.cart.infrastructure;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CartStore {
  private static final String CATALOG =
      """
      select o.combination_uuid as option_uuid, o.combination_name as option_label,
             p.product_uuid, p.product_name, p.shop_id, p.representative_image_url,
             p.regular_price + o.additional_price as regular_price,
             coalesce(p.sale_price, p.regular_price) + o.additional_price as sale_price,
             coalesce(i.stock_quantity, 0) as stock,
             case when p.is_displayed and p.product_status in ('ON_SALE', 'SELLING', 'ACTIVE')
                  and o.combination_status = 'ACTIVE' then true else false end as selling
      from product_option_combination o
      join product_detail_read p on p.product_id = o.product_id
      left join product_inventory i on i.option_combination_id = o.option_combination_id
      """;

  public record Product(
      String optionUuid,
      String optionLabel,
      String productUuid,
      String productName,
      long shopId,
      String representativeImageUrl,
      long regularPrice,
      long salePrice,
      int stock,
      boolean selling) {}

  public record Item(
      String uuid,
      String shopUuid,
      String productUuid,
      String optionUuid,
      int quantity,
      boolean selected) {}

  public record Shop(
      String uuid,
      long shopId,
      String shopPublicId,
      String name,
      Long couponId,
      String couponMode,
      Long baseFee,
      Long freeThreshold,
      String deliveryDescription) {}

  public record Coupon(
      long id,
      String name,
      String discountType,
      BigDecimal discountAmount,
      BigDecimal discountRate,
      BigDecimal maxDiscount,
      BigDecimal minAmount,
      boolean active,
      String issueStatus,
      LocalDateTime startsAt,
      LocalDateTime endsAt,
      LocalDateTime expiredAt,
      boolean liveRestricted) {}

  private final JdbcClient db;

  public void lock(String user) {
    db.sql(
            """
            insert into cart_member_lock (user_uuid) values (:user)
            on duplicate key update user_uuid = :user
            """)
        .param("user", user)
        .update();
  }

  public List<Shop> shops(String user) {
    return db.sql(
            """
            select c.cart_shop_uuid, c.shop_id, s.shop_uuid, s.shop_name, c.user_coupon_id,
                   c.coupon_mode, sp.base_fee, sp.free_shipping_threshold, sp.delivery_description
            from cart_shop c
            join shop s on s.shop_id = c.shop_id
            left join cart_shipping_policy sp on sp.shop_id = s.shop_id
            where c.user_uuid = :user order by c.cart_shop_id
            """)
        .param("user", user)
        .query(
            (rs, n) ->
                new Shop(
                    rs.getString(1),
                    rs.getLong(2),
                    rs.getString(3),
                    rs.getString(4),
                    rs.getObject(5, Long.class),
                    rs.getString(6),
                    rs.getObject(7, Long.class),
                    rs.getObject(8, Long.class),
                    rs.getString(9)))
        .list();
  }

  public List<Item> items(String user) {
    return db.sql(
            """
            select i.cart_item_uuid, c.cart_shop_uuid, i.product_uuid, i.option_combination_uuid,
                   i.quantity, i.is_selected
            from cart_items i join cart_shop c on c.cart_shop_id = i.cart_shop_id
            where c.user_uuid = :user and i.order_deleted_at is null order by i.cart_item_id
            """)
        .param("user", user)
        .query(
            (rs, n) ->
                new Item(
                    rs.getString(1),
                    rs.getString(2),
                    rs.getString(3),
                    rs.getString(4),
                    rs.getInt(5),
                    rs.getBoolean(6)))
        .list();
  }

  public Optional<Product> product(String optionId) {
    return db.sql(CATALOG + " where o.combination_uuid = :option")
        .param("option", optionId)
        .query(Product.class)
        .optional();
  }

  public Map<String, Product> products(List<String> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return db
        .sql(CATALOG + " where o.combination_uuid in (:ids)")
        .param("ids", ids)
        .query(Product.class)
        .list()
        .stream()
        .collect(java.util.stream.Collectors.toMap(Product::optionUuid, p -> p));
  }

  public List<Product> options(String productId) {
    return db.sql(CATALOG + " where p.product_uuid = :product order by o.option_combination_id")
        .param("product", productId)
        .query(Product.class)
        .list();
  }

  public void addShop(String uuid, String user, long shop) {
    db.sql("insert into cart_shop (cart_shop_uuid,user_uuid,shop_id) values (:uuid,:user,:shop)")
        .param("uuid", uuid)
        .param("user", user)
        .param("shop", shop)
        .update();
  }

  public void addItem(Item item) {
    db.sql(
            """
insert into cart_items
    (cart_item_uuid,cart_shop_id,product_uuid,option_combination_uuid,quantity,is_selected)
select :uuid,cart_shop_id,:product,:option,:quantity,:selected
from cart_shop where cart_shop_uuid=:shop
""")
        .param("uuid", item.uuid())
        .param("product", item.productUuid())
        .param("option", item.optionUuid())
        .param("quantity", item.quantity())
        .param("selected", item.selected())
        .param("shop", item.shopUuid())
        .update();
  }

  public void updateItem(Item item) {
    db.sql(
            """
update cart_items set option_combination_uuid=:option, quantity=:quantity, is_selected=:selected
where cart_item_uuid=:uuid
""")
        .param("option", item.optionUuid())
        .param("quantity", item.quantity())
        .param("selected", item.selected())
        .param("uuid", item.uuid())
        .update();
  }

  public void delete(List<String> ids) {
    if (!ids.isEmpty()) {
      db.sql("delete from cart_items where cart_item_uuid in (:ids)").param("ids", ids).update();
    }
  }

  public void select(List<String> ids, boolean selected) {
    if (!ids.isEmpty()) {
      db.sql("update cart_items set is_selected=:selected where cart_item_uuid in (:ids)")
          .param("selected", selected)
          .param("ids", ids)
          .update();
    }
  }

  public List<Coupon> coupons(String user, long shop) {
    return db.sql(
            """
select i.coupon_issue_id, c.coupon_name, c.discount_type, c.discount_amount, c.discount_rate,
       c.max_discount_amount, c.minimum_order_amount, c.is_active, i.issue_status,
       c.start_at, c.end_at, i.expired_at,
       (c.required_live_viewer_count is not null or exists(
           select 1 from live_coupons lc where lc.coupon_id = c.coupon_uuid
       )) as live_restricted
from shop_coupon_issue i join shop_coupon c on c.coupon_id = i.coupon_id
where i.user_uuid = :user and c.shop_id = :shop order by i.coupon_issue_id
""")
        .param("user", user)
        .param("shop", shop)
        .query(
            (rs, n) ->
                new Coupon(
                    rs.getLong(1),
                    rs.getString(2),
                    rs.getString(3),
                    rs.getBigDecimal(4),
                    rs.getBigDecimal(5),
                    rs.getBigDecimal(6),
                    rs.getBigDecimal(7),
                    rs.getBoolean(8),
                    rs.getString(9),
                    rs.getObject(10, LocalDateTime.class),
                    rs.getObject(11, LocalDateTime.class),
                    rs.getObject(12, LocalDateTime.class),
                    rs.getBoolean(13)))
        .list();
  }

  public void setCoupon(String shop, String mode, Long couponId) {
    db.sql(
            "update cart_shop set coupon_mode=:mode,user_coupon_id=:coupon where"
                + " cart_shop_uuid=:shop")
        .param("mode", mode)
        .param("coupon", couponId, java.sql.Types.BIGINT)
        .param("shop", shop)
        .update();
  }
}
