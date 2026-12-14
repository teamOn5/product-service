package com.teamon5.livepick.cart.infrastructure;

import com.teamon5.livepick.cart.application.CartResponse.ShippingPolicy;
import java.util.Map;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "cart.shipping")
public class CartShippingPolicies {

  private static final ShippingPolicy UNAVAILABLE = new ShippingPolicy("UNAVAILABLE", null, null);

  @Getter
  @Setter
  private Map<UUID, Policy> policies = Map.of();

  public ShippingPolicy forShop(UUID shopId) {
    var policy = policies.get(shopId);
    return policy == null ? UNAVAILABLE
        : new ShippingPolicy(
            policy.type().name(), policy.baseFee(), policy.freeShippingThreshold());
  }

  public enum Type { FREE, PAID, CONDITIONAL_FREE }

  public record Policy(Type type, Long baseFee, Long freeShippingThreshold) {
    public Policy {
      if (type == null || baseFee == null || baseFee < 0
          || (type == Type.FREE && baseFee != 0)
          || (type == Type.CONDITIONAL_FREE
              && (freeShippingThreshold == null || freeShippingThreshold < 1))
          || (type != Type.CONDITIONAL_FREE && freeShippingThreshold != null)) {
        throw new IllegalArgumentException("Invalid cart shipping policy");
      }
    }
  }
}
