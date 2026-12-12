/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.config;

import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import com.healthram.common.security.Realm;

/**
 * Settings of the auth domain, bound from {@code healthram.auth.*} and validated at startup: the
 * application refuses to start with an incomplete or unsafe configuration.
 *
 * @param otp SMS one-time-password settings (consumer sign-in)
 * @param login staff password sign-in settings
 * @param password staff password policy
 * @param totp staff authenticator-app settings
 * @param sessions session lifetimes per realm; both realms must have an entry
 * @param invitation staff invitation settings
 */
@Validated
@ConfigurationProperties(prefix = "healthram.auth")
public record AuthProperties(
    @Valid @NotNull Otp otp,
    @Valid @NotNull Login login,
    @Valid @NotNull Password password,
    @Valid @NotNull Totp totp,
    @NotNull Map<Realm, @Valid SessionPolicy> sessions,
    @Valid @NotNull Invitation invitation) {

  /**
   * Returns the session policy of a realm.
   *
   * @param realm the realm
   * @return the policy; never {@code null} after startup validation
   */
  public SessionPolicy sessionPolicy(Realm realm) {
    return sessions.get(realm);
  }

  /**
   * Startup check that every realm has a session policy.
   *
   * @return {@code true} if no realm is missing
   */
  @AssertTrue(message = "healthram.auth.sessions must define a policy for every realm")
  public boolean isSessionPolicyDefinedForEveryRealm() {
    return sessions != null && Arrays.stream(Realm.values()).allMatch(sessions::containsKey);
  }

  /**
   * SMS one-time-password settings. The screen flows fix 6 digits, 5 minutes, resend after 30
   * seconds and a 15-minute pause after 3 wrong codes.
   *
   * @param length number of digits
   * @param ttl how long an OTP is valid
   * @param resendCooldown minimum wait before another OTP can be sent to the same number
   * @param maxVerifyAttempts wrong codes allowed per mobile before sign-in pauses
   * @param lockout how long sign-in pauses; also the window in which wrong codes are counted
   * @param maxSendsPerMobilePerHour OTP SMS allowed per mobile number per hour
   * @param maxSendsPerIpPerHour OTP SMS allowed per client IP per hour (limits SMS-pumping fraud)
   * @param maxVerifiesPerIpPerHour OTP checks allowed per client IP per hour
   * @param hashSecret HMAC key for OTPs and for mobile numbers in rate-limit keys; 32+ characters
   */
  public record Otp(
      @Min(4) @Max(8) int length,
      @NotNull Duration ttl,
      @NotNull Duration resendCooldown,
      @Min(1) @Max(10) int maxVerifyAttempts,
      @NotNull Duration lockout,
      @Min(1) int maxSendsPerMobilePerHour,
      @Min(1) int maxSendsPerIpPerHour,
      @Min(1) int maxVerifiesPerIpPerHour,
      @NotBlank @Size(min = 32) String hashSecret) {}

  /**
   * Staff password sign-in settings.
   *
   * @param maxFailedAttempts consecutive wrong passwords before the account is temporarily locked
   * @param lockout how long the account stays locked
   * @param maxAttemptsPerIpPerHour sign-in attempts allowed per client IP per hour
   */
  public record Login(
      @Min(1) int maxFailedAttempts,
      @NotNull Duration lockout,
      @Min(1) int maxAttemptsPerIpPerHour) {}

  /**
   * Staff password policy, following NIST SP 800-63B: length matters, composition rules do not.
   *
   * @param minLength minimum length
   * @param maxLength maximum length; long passphrases must be allowed
   */
  public record Password(@Min(8) int minLength, @Min(64) @Max(1024) int maxLength) {}

  /**
   * Staff authenticator-app (TOTP, RFC 6238) settings.
   *
   * @param issuer the name shown in the authenticator app, for example {@code HealthRam}
   * @param encryptionKey Base64 of a random 32-byte AES key that encrypts TOTP seeds at rest; keep
   *     it in a secret manager, never in the database
   * @param challengeTtl how long a staff member has to enter the code after the password
   * @param maxAttempts wrong codes allowed per sign-in attempt before the password is needed again
   */
  public record Totp(
      @NotBlank String issuer,
      @NotBlank String encryptionKey,
      @NotNull Duration challengeTtl,
      @Min(1) @Max(10) int maxAttempts) {

    /**
     * Startup check that the encryption key is Base64 of exactly 32 bytes.
     *
     * @return {@code true} if usable
     */
    @AssertTrue(
        message = "healthram.auth.totp.encryption-key must be Base64 of 32 random bytes (AES-256)")
    public boolean isEncryptionKeyValid() {
      try {
        return encryptionKey != null && Base64.getDecoder().decode(encryptionKey).length == 32;
      } catch (IllegalArgumentException e) {
        return false;
      }
    }
  }

  /**
   * Session lifetimes for one realm.
   *
   * <p>For consumers, "Keep me signed in" replaces the idle and absolute timeouts with the number
   * of days in the runtime setting {@code consumer.session.keep_signed_in_days} (7 by default,
   * changeable by operations in admin screen 9.6).
   *
   * @param accessTokenTtl lifetime of an access token; keep short, since it cannot be recalled
   *     faster than this without a revocation check
   * @param idleTimeout the session ends if the refresh token is not used within this time
   * @param absoluteTimeout the session ends this long after sign-in, regardless of activity
   */
  public record SessionPolicy(
      @NotNull Duration accessTokenTtl,
      @NotNull Duration idleTimeout,
      @NotNull Duration absoluteTimeout) {

    /**
     * Startup check that the lifetimes are ordered access token ≤ idle ≤ absolute.
     *
     * @return {@code true} if they are
     */
    @AssertTrue(
        message = "session lifetimes must satisfy accessTokenTtl <= idleTimeout <= absoluteTimeout")
    public boolean isOrdered() {
      return accessTokenTtl != null
          && idleTimeout != null
          && absoluteTimeout != null
          && accessTokenTtl.compareTo(idleTimeout) <= 0
          && idleTimeout.compareTo(absoluteTimeout) <= 0;
    }
  }

  /**
   * Staff invitations. A new staff member, or one whose access was reset, receives a one-time link
   * to set their own password; nobody else ever sees it.
   *
   * @param ttl how long a link stays valid
   * @param acceptUrl the staff portal page that opens the link; the token is appended as {@code
   *     ?token=…}
   * @param maxAcceptsPerIpPerHour link uses allowed per client IP per hour
   */
  public record Invitation(
      @NotNull Duration ttl, @NotBlank String acceptUrl, @Min(1) int maxAcceptsPerIpPerHour) {

    /**
     * Startup check that links go to an HTTPS page, or to localhost during development.
     *
     * @return {@code true} if safe
     */
    @AssertTrue(message = "healthram.auth.invitation.accept-url must be an https:// URL")
    public boolean isAcceptUrlSafe() {
      return acceptUrl != null
          && (acceptUrl.startsWith("https://") || acceptUrl.startsWith("http://localhost"));
    }
  }
}
