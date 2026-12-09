/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.security;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.healthram.config.AppProperties;
import com.healthram.domain.auth.security.JwtAuthFilter;

import lombok.RequiredArgsConstructor;

/**
 * Spring Security configuration for HealthRam.
 *
 * <p>Key decisions:
 *
 * <ul>
 *   <li>Stateless sessions – no {@code HttpSession} is ever created.
 *   <li>CSRF disabled – REST API consumed by mobile apps and SPAs with Bearer tokens.
 *   <li>JWT filter inserted before {@link UsernamePasswordAuthenticationFilter}.
 *   <li>CORS configured from {@link AppProperties.Cors}.
 *   <li>All requests require authentication except the exempted URL list.
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

  private final JwtAuthFilter jwtAuthFilter;
  private final AppProperties appProperties;

  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    var exempted =
        appProperties.security().exemptedUrls() != null
            ? appProperties.security().exemptedUrls().toArray(String[]::new)
            : new String[0];

    http.csrf(AbstractHttpConfigurer::disable)
        .cors(cors -> cors.configurationSource(corsConfigurationSource()))
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(HttpMethod.OPTIONS, "/**")
                    .permitAll()
                    .requestMatchers(exempted)
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

    return http.build();
  }

  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    var corsConfig = new CorsConfiguration();
    var props = appProperties.cors();

    if (props != null) {
      corsConfig.setAllowedOrigins(props.allowedOrigins());
      corsConfig.setAllowedMethods(props.allowedMethods());
      corsConfig.setAllowedHeaders(
          props.allowedHeaders() != null ? props.allowedHeaders() : List.of("*"));
      corsConfig.setAllowCredentials(props.allowCredentials());
      corsConfig.setMaxAge(props.maxAge());
    }

    var source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", corsConfig);
    return source;
  }

  @Bean
  public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
      throws Exception {
    return config.getAuthenticationManager();
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }
}
