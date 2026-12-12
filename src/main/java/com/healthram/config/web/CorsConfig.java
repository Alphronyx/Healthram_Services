/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.web;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** Registers the CORS policy, which Spring Security applies before authentication. */
@Configuration
public class CorsConfig {

  /**
   * Builds the CORS policy from {@link CorsProperties}.
   *
   * @param properties the CORS properties
   * @return the policy, applied to every path
   */
  @Bean
  public CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
    var cors = new CorsConfiguration();
    cors.setAllowedOrigins(properties.allowedOrigins());
    cors.setAllowedMethods(properties.allowedMethods());
    cors.setAllowedHeaders(properties.allowedHeaders());
    if (properties.exposedHeaders() != null) {
      cors.setExposedHeaders(properties.exposedHeaders());
    }
    cors.setAllowCredentials(false);
    cors.setMaxAge(properties.maxAge());

    var source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", cors);
    return source;
  }
}
