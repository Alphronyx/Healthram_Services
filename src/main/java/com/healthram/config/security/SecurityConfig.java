/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.security;

import java.util.Map;

import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.info.InfoEndpoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/**
 * The HTTP security policy.
 *
 * <ul>
 *   <li><b>Stateless.</b> No HTTP session or cookie is ever created; every request carries a bearer
 *       access token, verified by the OAuth 2.0 resource-server filter with {@link JwtConfig}'s
 *       decoder.
 *   <li><b>CSRF disabled.</b> CSRF exploits cookies that browsers attach automatically; bearer
 *       tokens are attached by the client code, so the attack does not apply.
 *   <li><b>Deny by default.</b> Only the endpoints listed in {@link #PUBLIC_ENDPOINTS}, health and
 *       info probes, and API docs are public; everything else needs a valid token, and
 *       {@code @PreAuthorize} adds role checks per endpoint.
 *   <li><b>Security headers.</b> HSTS, a restrictive Content-Security-Policy, {@code
 *       X-Frame-Options: DENY}, {@code X-Content-Type-Options: nosniff}, {@code Referrer-Policy:
 *       no-referrer} and {@code Cache-Control: no-store} (OWASP Secure Headers, REST Security Cheat
 *       Sheet).
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

  /** Unauthenticated endpoints. Keep this list short; review every addition. */
  static final String[] PUBLIC_ENDPOINTS = {
    "/v1/auth/otp",
    "/v1/auth/otp/verify",
    "/v1/auth/staff/login",
    "/v1/auth/staff/login/verify",
    "/v1/auth/staff/invitation/accept",
    "/v1/auth/token/refresh",
    // PIN / fingerprint sign-in: the phone's signature and the PIN are the proof
    "/v1/auth/device-sign-in/policy",
    "/v1/auth/device-sign-in/challenge",
    "/v1/auth/device-sign-in/verify",
    "/.well-known/jwks.json",
    // Languages for the first screen (1.1), before the patient has an account
    "/v1/languages",
    "/v1/app-config",
    // Proof that "send OTP" comes from the genuine app (screen 1.2), before sign-in
    "/v1/auth/attestation/challenge",
    "/v1/auth/attestation/apple-keys",
    // Terms of Use, Privacy Policy and consent texts: read before sign-up (DPDP Act 2023)
    "/v1/legal-documents/*/latest",
    "/v1/legal-documents/*/pdf",
    "/error"
  };

  /** API documentation; springdoc is switched off in production, so these return 404 there. */
  private static final String[] API_DOCS = {
    "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html"
  };

  /**
   * Builds the filter chain.
   *
   * @param http the security builder
   * @param authenticatedUserConverter turns a verified token into the authenticated user
   * @param problemDetailSecurityHandler writes 401/403 problem details
   * @param headers security-header settings
   * @return the filter chain
   * @throws Exception if the configuration is invalid
   */
  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      AuthenticatedUserConverter authenticatedUserConverter,
      ProblemDetailSecurityHandler problemDetailSecurityHandler,
      SecurityHeadersProperties headers)
      throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
        .cors(Customizer.withDefaults())
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .headers(
            header ->
                header
                    .contentSecurityPolicy(
                        csp -> csp.policyDirectives(headers.contentSecurityPolicy()))
                    .frameOptions(frame -> frame.deny())
                    .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
                    .httpStrictTransportSecurity(
                        hsts ->
                            hsts.includeSubDomains(true)
                                .maxAgeInSeconds(headers.hstsMaxAge().toSeconds())))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(PUBLIC_ENDPOINTS)
                    .permitAll()
                    .requestMatchers(API_DOCS)
                    .permitAll()
                    .requestMatchers(EndpointRequest.to(HealthEndpoint.class, InfoEndpoint.class))
                    .permitAll()
                    .requestMatchers(EndpointRequest.toAnyEndpoint())
                    .hasRole("ADMIN")
                    .anyRequest()
                    .authenticated())
        .oauth2ResourceServer(
            resourceServer ->
                resourceServer
                    .jwt(jwt -> jwt.jwtAuthenticationConverter(authenticatedUserConverter))
                    .authenticationEntryPoint(problemDetailSecurityHandler)
                    .accessDeniedHandler(problemDetailSecurityHandler))
        .exceptionHandling(
            exceptions ->
                exceptions
                    .authenticationEntryPoint(problemDetailSecurityHandler)
                    .accessDeniedHandler(problemDetailSecurityHandler));
    return http.build();
  }

  /**
   * Password encoder for staff passwords.
   *
   * <p>New hashes use Argon2id with the OWASP Password Storage Cheat Sheet minimum (19 MiB memory,
   * 2 iterations, parallelism 1). Hashes carry an {@code {id}} prefix, so the algorithm or its
   * parameters can be changed later: older hashes still verify and are upgraded at the next
   * sign-in.
   *
   * <p>Hashes without a prefix (as written by database scripts) are read by their own format:
   * {@code $argon2…} as Argon2 and {@code $2a$/$2b$/$2y$} as BCrypt; anything else never matches.
   *
   * @return the encoder
   */
  @Bean
  public PasswordEncoder passwordEncoder() {
    var argon2 = new Argon2PasswordEncoder(16, 32, 1, 19 * 1024, 2);
    var bcrypt = new BCryptPasswordEncoder();
    var encoder =
        new DelegatingPasswordEncoder("argon2", Map.of("argon2", argon2, "bcrypt", bcrypt));
    encoder.setDefaultPasswordEncoderForMatches(new UnprefixedHashMatcher(argon2, bcrypt));
    return encoder;
  }

  /** Verifies hashes stored without an {@code {id}} prefix; never encodes. */
  private record UnprefixedHashMatcher(PasswordEncoder argon2, PasswordEncoder bcrypt)
      implements PasswordEncoder {

    @Override
    public String encode(CharSequence rawPassword) {
      throw new UnsupportedOperationException("encode with the delegating encoder");
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
      if (encodedPassword == null) {
        return false;
      }
      try {
        if (encodedPassword.startsWith("$argon2")) {
          return argon2.matches(rawPassword, encodedPassword);
        }
        if (encodedPassword.matches("^\\$2[aby]\\$.*")) {
          return bcrypt.matches(rawPassword, encodedPassword);
        }
      } catch (RuntimeException malformedHash) {
        return false;
      }
      return false;
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
      return true;
    }
  }
}
