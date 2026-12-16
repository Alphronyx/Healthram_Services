/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;

import com.healthram.domain.auth.enums.DevicePlatform;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code identity.device}: a device an account has signed in from. The installation id the app
 * reports is stored only as a hash ({@code fingerprint_hash}).
 */
@Entity
@Table(schema = "identity", name = "device")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Device {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID userId;

  private String deviceLabel;

  @Column(nullable = false)
  private DevicePlatform platform;

  private String pushToken;

  @Column(nullable = false, updatable = false)
  private String fingerprintHash;

  @Column(nullable = false, updatable = false)
  private Instant firstSeenAt;

  @Column(nullable = false)
  private Instant lastActiveAt;

  /** Set when the user confirms the device (for example with their PIN). */
  @Column(nullable = false)
  private boolean trusted;

  /**
   * Registers a device seen for the first time.
   *
   * @param userId the account
   * @param platform the platform
   * @param fingerprintHash hash of the app's installation id
   * @param label a name the user recognises, or {@code null}
   * @param pushToken the push token, or {@code null}
   * @param now the current time
   * @return the device
   */
  public static Device firstSeen(
      UUID userId,
      DevicePlatform platform,
      String fingerprintHash,
      String label,
      String pushToken,
      Instant now) {
    var device = new Device();
    device.userId = userId;
    device.platform = platform;
    device.fingerprintHash = fingerprintHash;
    device.deviceLabel = label;
    device.pushToken = pushToken;
    device.firstSeenAt = now;
    device.lastActiveAt = now;
    return device;
  }

  /**
   * Records a new sign-in from this device, keeping known details the client did not resend.
   *
   * @param platform the platform
   * @param label the label, or {@code null}
   * @param pushToken the push token, or {@code null}
   * @param now the current time
   */
  public void seenAgain(DevicePlatform platform, String label, String pushToken, Instant now) {
    this.platform = platform;
    if (label != null) {
      this.deviceLabel = label;
    }
    if (pushToken != null) {
      this.pushToken = pushToken;
    }
    this.lastActiveAt = now;
  }

  /** Marks the device as trusted: the user set up PIN or fingerprint sign-in on it. */
  public void trust() {
    this.trusted = true;
  }
}
