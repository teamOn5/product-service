package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.application.ManageProducts;
import com.teamon5.livepick.product.application.ProductRegistrationStore;
import com.teamon5.livepick.product.application.RegisterProduct;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "livepick.product.registration", name = "enabled")
class ProductRegistrationConfiguration {
  @Bean
  ProductRegistrationReferences productRegistrationReferences(
      @Value("${livepick.product.registration.shop-base-url}") String shopBaseUrl,
      @Value("${livepick.product.registration.category-base-url}") String categoryBaseUrl) {
    var requestFactory = new JdkClientHttpRequestFactory(
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
    requestFactory.setReadTimeout(Duration.ofSeconds(3));
    var builder = RestClient.builder().requestFactory(requestFactory);
    return new ProductRegistrationReferences(
        builder.baseUrl(shopBaseUrl).build(), builder.baseUrl(categoryBaseUrl).build());
  }

  @Bean
  ProductRegistrationStore productRegistrationStore(
      JdbcTemplate jdbcTemplate, ProductRegistrationReferences references) {
    return new JdbcProductRegistrationStore(jdbcTemplate, references);
  }

  @Bean
  ManageProducts manageProducts(JdbcTemplate jdbcTemplate, ProductRegistrationReferences references) {
    return new ManageProducts(
        new JdbcProductCatalog(new NamedParameterJdbcTemplate(jdbcTemplate)), references);
  }

  @Bean
  RegisterProduct registerProduct(ProductRegistrationStore store) {
    return new RegisterProduct(store);
  }
}
