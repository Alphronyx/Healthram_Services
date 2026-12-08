/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC customisations for HealthRam.
 *
 * <p>CORS is handled centrally in {@link com.healthram.config.security.SecurityConfig} via Spring
 * Security's {@code CorsConfigurationSource}. This class is intentionally kept minimal and exists
 * as an extension point for future MVC customisations (e.g. interceptors, formatters).
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {
  // Add HandlerInterceptors, MessageConverters, or ArgumentResolvers here as needed.
}
