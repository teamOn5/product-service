package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.application.ProductRegistrationStore;
import com.teamon5.livepick.product.application.RegisterProduct;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "livepick.product.registration", name = "enabled")
class ProductRegistrationConfiguration {
  @Bean
  ProductRegistrationStore productRegistrationStore(JdbcTemplate jdbcTemplate) {
    return new JdbcProductRegistrationStore(jdbcTemplate);
  }

  @Bean
  RegisterProduct registerProduct(ProductRegistrationStore store) {
    return new RegisterProduct(store);
  }
}
