/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl.attestation;

/**
 * The outcome of checking a proof.
 *
 * @param result passed, failed, or not checkable because the provider could not be reached
 * @param reason why it failed, for logs and metrics; short and without personal data
 */
public record AttestationVerdict(Result result, String reason) {

  /** The kinds of outcome. */
  public enum Result {
    /** The proof is valid. */
    PASSED,
    /** The proof is missing, invalid, replayed or from a modified app or device. */
    FAILED,
    /** Google or Cloudflare could not be reached; nothing is known about the request. */
    UNAVAILABLE
  }

  /**
   * Returns a valid outcome.
   *
   * @return the verdict
   */
  public static AttestationVerdict passed() {
    return new AttestationVerdict(Result.PASSED, "ok");
  }

  /**
   * Returns a failed outcome.
   *
   * @param reason why
   * @return the verdict
   */
  public static AttestationVerdict failed(String reason) {
    return new AttestationVerdict(Result.FAILED, reason);
  }

  /**
   * Returns an outcome for a provider that could not be reached.
   *
   * @param reason which provider and how
   * @return the verdict
   */
  public static AttestationVerdict unavailable(String reason) {
    return new AttestationVerdict(Result.UNAVAILABLE, reason);
  }

  /**
   * Reports whether the proof is valid.
   *
   * @return {@code true} if passed
   */
  public boolean isPassed() {
    return result == Result.PASSED;
  }
}
