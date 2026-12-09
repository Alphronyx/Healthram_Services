/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.openapi;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

/**
 * OpenAPI 3 / Swagger UI configuration for HealthRam.
 *
 * <p>Accessible at {@code /swagger-ui.html} (exempted from JWT authentication).
 */
@Configuration
public class OpenApiConfig {

  private static final String BEARER_SCHEME = "bearerAuth";

  @Value("${spring.application.name:healthram-service}")
  private String appName;

  @Bean
  public OpenAPI healthRamOpenApi() {
    var securityScheme =
        new SecurityScheme()
            .name(BEARER_SCHEME)
            .type(SecurityScheme.Type.HTTP)
            .scheme("bearer")
            .bearerFormat("JWT")
            .description(
                "JWT obtained from POST /v1/auth/verify-otp. "
                    + "Pass as: Authorization: Bearer <token>");

    return new OpenAPI()
        .info(
            new Info()
                .title("HealthRam API")
                .description(
                    "Chronic medicine delivery platform – prescription verification, ordering,"
                        + " pharmacy fulfilment and delivery.")
                .version("1.0.0")
                .contact(
                    new Contact()
                        .name("HealthRam Engineering")
                        .email("engineering@healthram.example"))
                .license(new License().name("Proprietary").url("https://healthram.example/terms")))
        .servers(
            List.of(
                new Server().url("/healthram/api").description("Current environment"),
                new Server().url("https://api.healthram.example").description("Production")))
        .components(new Components().addSecuritySchemes(BEARER_SCHEME, securityScheme))
        .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
  }
}
