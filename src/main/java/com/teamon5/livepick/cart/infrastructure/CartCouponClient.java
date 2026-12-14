package com.teamon5.livepick.cart.infrastructure;

import com.teamon5.livepick.cart.application.CartResponse.CouponOption;
import com.teamon5.livepick.cart.application.CartResponse.Coupons;
import com.teamon5.livepick.cart.domain.CartFailure;
import com.teamon5.livepick.cart.domain.CartFailure.Code;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class CartCouponClient {

  private static final int PAGE_SIZE = 100;

  private final RestClient gateway;

  public CartCouponClient(@Value("${CART_COUPON_GATEWAY_URL:}") String gatewayUrl) {
    var factory = new JdkClientHttpRequestFactory(
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
    factory.setReadTimeout(Duration.ofSeconds(3));
    gateway = gatewayUrl.isBlank() ? null
        : RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
  }

  public boolean isConfigured() {
    return gateway != null;
  }

  public Coupons getCoupons(String authorization, UUID shopId, long subtotal, boolean hasItems) {
    if (gateway == null) {
      throw new CartFailure(Code.COUPON_SERVICE_UNAVAILABLE);
    }
    if (authorization == null || !authorization.startsWith("Bearer ")
        || authorization.substring(7).isBlank()) {
      throw new CartFailure(Code.UNAUTHENTICATED);
    }
    List<CouponOption> coupons = new ArrayList<>();
    int page = 0;
    boolean hasNext;
    do {
      var data = fetch(authorization, shopId, subtotal, page++);
      for (var coupon : data.content()) {
        boolean eligible = hasItems && Boolean.TRUE.equals(coupon.usable());
        long discount = eligible && coupon.expectedDiscountAmount() != null
            ? Math.max(0, Math.min(subtotal, coupon.expectedDiscountAmount().longValue())) : 0;
        String reason = eligible ? null
            : hasItems ? "MINIMUM_ORDER_AMOUNT" : "NO_SELECTED_ITEMS";
        coupons.add(new CouponOption(coupon.userCouponId(), coupon.couponName(), eligible,
            discount, reason));
      }
      hasNext = data.hasNext();
    } while (hasNext);
    UUID recommended = coupons.stream().filter(CouponOption::eligible)
        .sorted(Comparator.comparingLong(CouponOption::estimatedDiscount).reversed()
            .thenComparing(CouponOption::userCouponId))
        .map(CouponOption::userCouponId).findFirst().orElse(null);
    return new Coupons(coupons.size(), recommended, List.copyOf(coupons));
  }

  private Result fetch(String authorization, UUID shopId, long subtotal, int page) {
    try {
      var body = gateway.get().uri(builder -> builder.path("/api/v1/coupons/me")
              .queryParam("status", "ISSUED").queryParam("shopId", shopId)
              .queryParam("orderAmount", subtotal).queryParam("page", page)
              .queryParam("size", PAGE_SIZE).build())
          .header(HttpHeaders.AUTHORIZATION, authorization).retrieve().body(Envelope.class);
      if (body == null || body.data() == null || body.data().content() == null
          || body.data().page() != page) {
        throw new CartFailure(Code.COUPON_SERVICE_UNAVAILABLE);
      }
      return body.data();
    } catch (RestClientResponseException ex) {
      throw new CartFailure(ex.getStatusCode().value() == 401
          ? Code.UNAUTHENTICATED : Code.COUPON_SERVICE_UNAVAILABLE);
    } catch (RestClientException ex) {
      throw new CartFailure(Code.COUPON_SERVICE_UNAVAILABLE);
    }
  }

  record Envelope(Result data) {}

  record Result(List<CouponData> content, int page, boolean hasNext) {}

  record CouponData(UUID userCouponId, String couponName, Boolean usable,
                    BigDecimal expectedDiscountAmount) {}
}
