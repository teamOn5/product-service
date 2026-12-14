package com.teamon5.livepick;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
@SecurityScheme(name = "accessToken", type = SecuritySchemeType.HTTP,
    scheme = "bearer", bearerFormat = "JWT",
    description = "Gateway Swagger에서 로그인으로 받은 액세스 토큰을 입력합니다.")
public class ProductServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProductServiceApplication.class, args);
    }

}
