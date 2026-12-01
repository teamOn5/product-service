package com.teamon5.livepick.cart.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class CartSecurity {
  @Bean
  SecurityFilterChain cartApiSecurity(
      HttpSecurity http,
      @Value("${cart.auth.issuer:}") String issuer,
      @Value("${cart.auth.audience:}") String audience,
      @Value("${cart.auth.jwk-set-uri:}") String jwks)
      throws Exception {
    http.securityMatcher("/api/v1/cart", "/api/v1/cart/**", "/api/v1/orders/checkout")
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(
            e ->
                e.authenticationEntryPoint(
                    (request, response, failure) -> {
                      response.setStatus(401);
                      response.setHeader("WWW-Authenticate", "Bearer");
                      response.setContentType("application/json");
                      response
                          .getWriter()
                          .write(
                              "{\"code\":\"UNAUTHENTICATED\",\"message\":\"A valid member token is"
                                  + " required\",\"requestId\":\""
                                  + java.util.UUID.randomUUID()
                                  + "\"}");
                    }));
    if (issuer.isBlank() || audience.isBlank() || jwks.isBlank()) {
      return http.authorizeHttpRequests(a -> a.anyRequest().denyAll()).build();
    }
    var decoder = NimbusJwtDecoder.withJwkSetUri(jwks).build();
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefaultWithIssuer(issuer), new JwtAudienceValidator(audience)));
    return http.authorizeHttpRequests(a -> a.anyRequest().authenticated())
        .oauth2ResourceServer(s -> s.jwt(j -> j.decoder(decoder)))
        .build();
  }
}
