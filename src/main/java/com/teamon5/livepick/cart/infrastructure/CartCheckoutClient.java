package com.teamon5.livepick.cart.infrastructure;

import com.teamon5.livepick.cart.application.CartService.CartError;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@RequiredArgsConstructor
public class CartCheckoutClient {

  private final Environment environment;
  private final RestClient client = createClient();

  private static RestClient createClient() {
    var requests = new SimpleClientHttpRequestFactory();
    requests.setConnectTimeout(Duration.ofSeconds(2));
    requests.setReadTimeout(Duration.ofSeconds(5));
    return RestClient.builder().requestFactory(requests).build();
  }

  public record CheckoutRequest(List<UUID> cartItemIds) {}

  public record CheckoutResult(
      String checkoutId,
      long itemsAmount,
      long shippingAmount,
      long couponDiscount,
      long estimatedPayableAmount) {}

  public CheckoutResult preview(String authorization, List<UUID> ids) {
    String checkoutUrl = environment.getProperty("cart.checkout.url", "");
    if (checkoutUrl.isBlank()) {
      throw new CartError(503, "CHECKOUT_UNAVAILABLE", "Order checkout is unavailable");
    }
    try {
      CheckoutResult result =
          client
              .post()
              .uri(URI.create(checkoutUrl))
              .header(HttpHeaders.AUTHORIZATION, authorization)
              .contentType(MediaType.APPLICATION_JSON)
              .body(new CheckoutRequest(ids))
              .retrieve()
              .body(CheckoutResult.class);
      if (result == null || result.checkoutId() == null || result.checkoutId().isBlank()) {
        throw new CartError(
            502, "CHECKOUT_UNAVAILABLE", "Order checkout returned an invalid response");
      }
      return result;
    } catch (RestClientException ex) {
      throw new CartError(502, "CHECKOUT_UNAVAILABLE", "Order checkout did not complete");
    }
  }
}
