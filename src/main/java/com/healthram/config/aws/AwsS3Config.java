/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.aws;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.healthram.config.AppProperties;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * AWS S3 configuration for HealthRam.
 *
 * <p>Both beans are conditionally created only when {@code healthram.aws.s3.enabled=true}. This
 * allows local development without AWS credentials while keeping the same code path in deployed
 * environments.
 *
 * <p>Credentials are resolved via the standard AWS {@link DefaultCredentialsProvider} chain:
 * environment variables → system properties → IAM instance profile → ECS task role.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class AwsS3Config {

  private final AppProperties appProperties;

  @Bean
  @ConditionalOnProperty(prefix = "healthram.aws.s3", name = "enabled", havingValue = "true")
  public S3Client s3Client() {
    var region = Region.of(appProperties.aws().region());
    log.info("Initialising S3Client for region={}", region);
    return S3Client.builder()
        .region(region)
        .credentialsProvider(DefaultCredentialsProvider.create())
        .build();
  }

  @Bean
  @ConditionalOnProperty(prefix = "healthram.aws.s3", name = "enabled", havingValue = "true")
  public S3Presigner s3Presigner() {
    var region = Region.of(appProperties.aws().region());
    return S3Presigner.builder()
        .region(region)
        .credentialsProvider(DefaultCredentialsProvider.create())
        .build();
  }
}
