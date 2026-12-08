/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.infrastructure.storage;

import com.healthram.common.exception.StorageException;
import com.healthram.config.AppProperties;
import java.net.URL;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

/**
 * AWS S3 storage service for prescription images, PDFs, invoices, and support attachments.
 *
 * <p>This bean is only active when {@code healthram.aws.s3.enabled=true}. In local dev, all
 * upload/download calls are no-ops and the service logs a warning.
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "healthram.aws.s3", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class S3StorageService {

  private final S3Client s3Client;
  private final S3Presigner s3Presigner;
  private final AppProperties appProperties;

  /**
   * Uploads a multipart file to S3.
   *
   * @param folder folder path prefix (e.g. {@code "prescriptions/"})
   * @param file the file to upload
   * @return the S3 object key
   */
  public String upload(String folder, MultipartFile file) {
    var bucket = appProperties.aws().s3().bucket();
    var key = folder + UUID.randomUUID() + "_" + file.getOriginalFilename();
    try {
      var request =
          PutObjectRequest.builder()
              .bucket(bucket)
              .key(key)
              .contentType(file.getContentType())
              .contentLength(file.getSize())
              .build();
      s3Client.putObject(request, RequestBody.fromBytes(file.getBytes()));
      log.info("Uploaded to S3: bucket={}, key={}", bucket, key);
      return key;
    } catch (Exception ex) {
      throw new StorageException("Failed to upload file to S3: " + ex.getMessage(), ex);
    }
  }

  /**
   * Generates a pre-signed URL for the given S3 object key.
   *
   * @param key S3 object key
   * @return pre-signed URL valid for the configured TTL
   */
  public URL generatePresignedUrl(String key) {
    var ttlMinutes = appProperties.aws().s3().presignedUrlTtlMinutes();
    try {
      var presignRequest =
          GetObjectPresignRequest.builder()
              .signatureDuration(Duration.ofMinutes(ttlMinutes))
              .getObjectRequest(
                  GetObjectRequest.builder()
                      .bucket(appProperties.aws().s3().bucket())
                      .key(key)
                      .build())
              .build();
      return s3Presigner.presignGetObject(presignRequest).url();
    } catch (Exception ex) {
      throw new StorageException("Failed to generate pre-signed URL: " + ex.getMessage(), ex);
    }
  }

  /**
   * Deletes an object from S3.
   *
   * @param key S3 object key
   */
  public void delete(String key) {
    try {
      s3Client.deleteObject(
          DeleteObjectRequest.builder()
              .bucket(appProperties.aws().s3().bucket())
              .key(key)
              .build());
      log.info("Deleted from S3: key={}", key);
    } catch (Exception ex) {
      throw new StorageException("Failed to delete S3 object: " + ex.getMessage(), ex);
    }
  }
}
