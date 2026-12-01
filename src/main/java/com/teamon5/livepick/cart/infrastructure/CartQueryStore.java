package com.teamon5.livepick.cart.infrastructure;

import com.teamon5.livepick.cart.application.CartQueryService.QueryPort;
import com.teamon5.livepick.cart.domain.CartReadModel.Coupon;
import com.teamon5.livepick.cart.domain.CartReadModel.Item;
import com.teamon5.livepick.cart.domain.CartReadModel.Product;
import com.teamon5.livepick.cart.domain.CartReadModel.Shop;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CartQueryStore implements QueryPort {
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
      left join (select option_combination_id, min(stock_quantity) as stock_quantity
                 from product_inventory group by option_combination_id) i
             on i.option_combination_id = o.option_combination_id
      """;
  private final JdbcClient db;

  public List<Shop> shops(String user) {
    return db.sql("""
        select c.cart_shop_uuid as uuid, c.shop_id, s.shop_uuid as shop_public_id,
               s.shop_name as name, c.user_coupon_id as coupon_id, c.coupon_mode,
               sp.base_fee, sp.free_shipping_threshold as free_threshold, sp.delivery_description
        from cart_shop c join shop s on s.shop_id=c.shop_id
        left join cart_shipping_policy sp on sp.shop_id=s.shop_id
        where c.user_uuid=:user order by c.cart_shop_id
        """).param("user", user).query(Shop.class).list();
  }

  public List<Item> items(String user) {
    return db.sql("""
        select i.cart_item_uuid as uuid, c.cart_shop_uuid as shop_uuid, i.product_uuid,
               i.option_combination_uuid as option_uuid, i.quantity, i.is_selected as selected
        from cart_items i join cart_shop c on c.cart_shop_id=i.cart_shop_id
        where c.user_uuid=:user and i.order_deleted_at is null order by i.cart_item_id
        """).param("user", user).query(Item.class).list();
  }

  public Map<String, Product> products(List<String> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return db.sql(CATALOG + " where o.combination_uuid in (:ids)").param("ids", ids)
        .query(Product.class).list().stream().collect(
            java.util.stream.Collectors.toMap(Product::optionUuid, p -> p));
  }

  public List<Coupon> coupons(String user, long shop) {
    return db.sql("""
        select i.coupon_issue_id as id, c.coupon_name as name, c.discount_type, c.discount_amount,
               c.discount_rate, c.max_discount_amount as max_discount, c.minimum_order_amount as min_amount,
               c.is_active as active, i.issue_status, c.start_at as starts_at, c.end_at as ends_at,
               i.expired_at, (c.required_live_viewer_count is not null or exists(
                 select 1 from live_coupons lc where lc.coupon_id=c.coupon_uuid
               )) as live_restricted
        from shop_coupon_issue i join shop_coupon c on c.coupon_id=i.coupon_id
        where i.user_uuid=:user and c.shop_id=:shop order by i.coupon_issue_id
        """).param("user", user).param("shop", shop).query(Coupon.class).list();
  }
}
