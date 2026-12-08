/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.constant;

/**
 * Platform-wide error codes for HealthRam.
 *
 * <p>Format: {@code HR{DOMAIN_PREFIX}{3-digit-number}}.
 *
 * <p>These codes are returned in {@link com.healthram.common.response.ApiResponse#errorCode()} and
 * are used by client applications to show domain-specific error messages.
 */
public final class ErrorCodes {

  private ErrorCodes() {}

  // ─── Generic / Infrastructure ─────────────────────────────────────────
  public static final String HRGEN001 = "HRGEN001"; // Validation error
  public static final String HRGEN002 = "HRGEN002"; // Unexpected internal error
  public static final String HRGEN003 = "HRGEN003"; // Duplicate record
  public static final String HRGEN004 = "HRGEN004"; // File too large

  // ─── Authentication / OTP ─────────────────────────────────────────────
  public static final String HRAUTH001 = "HRAUTH001"; // Invalid OTP
  public static final String HRAUTH002 = "HRAUTH002"; // OTP expired
  public static final String HRAUTH003 = "HRAUTH003"; // Not authenticated
  public static final String HRAUTH004 = "HRAUTH004"; // Access denied / forbidden
  public static final String HRAUTH005 = "HRAUTH005"; // JWT expired
  public static final String HRAUTH006 = "HRAUTH006"; // JWT malformed / invalid
  public static final String HRAUTH007 = "HRAUTH007"; // Account locked (too many OTP attempts)
  public static final String HRAUTH008 = "HRAUTH008"; // OTP resend too soon

  // ─── Patient ──────────────────────────────────────────────────────────
  public static final String HRPAT001 = "HRPAT001"; // Patient not found
  public static final String HRPAT002 = "HRPAT002"; // Mobile number already registered
  public static final String HRPAT003 = "HRPAT003"; // Invalid mobile number format
  public static final String HRPAT004 = "HRPAT004"; // Profile incomplete

  // ─── Prescription ─────────────────────────────────────────────────────
  public static final String HRPRES001 = "HRPRES001"; // Prescription business rule violation
  public static final String HRPRES002 = "HRPRES002"; // Prescription not found
  public static final String HRPRES003 = "HRPRES003"; // Prescription expired
  public static final String HRPRES004 = "HRPRES004"; // Prescription image unreadable
  public static final String HRPRES005 = "HRPRES005"; // Allergy conflict

  // ─── Order ────────────────────────────────────────────────────────────
  public static final String HRORD001 = "HRORD001"; // Order business rule violation
  public static final String HRORD002 = "HRORD002"; // Order not found
  public static final String HRORD003 = "HRORD003"; // Refill not yet eligible
  public static final String HRORD004 = "HRORD004"; // Order already dispatched – cannot cancel
  public static final String HRORD005 = "HRORD005"; // Payment failed

  // ─── Medicine ─────────────────────────────────────────────────────────
  public static final String HRMED001 = "HRMED001"; // Medicine not found
  public static final String HRMED002 = "HRMED002"; // Medicine not in catalogue

  // ─── Pharmacy ─────────────────────────────────────────────────────────
  public static final String HRPHA001 = "HRPHA001"; // Pharmacy business rule violation
  public static final String HRPHA002 = "HRPHA002"; // Pharmacy not found
  public static final String HRPHA003 = "HRPHA003"; // Pharmacy not active

  // ─── Delivery ─────────────────────────────────────────────────────────
  public static final String HRDEL001 = "HRDEL001"; // Invalid delivery OTP
  public static final String HRDEL002 = "HRDEL002"; // Delivery not found
  public static final String HRDEL003 = "HRDEL003"; // Delivery already confirmed

  // ─── Care / Dose ──────────────────────────────────────────────────────
  public static final String HRCARE001 = "HRCARE001"; // Dose schedule not found

  // ─── Billing ──────────────────────────────────────────────────────────
  public static final String HRBIL001 = "HRBIL001"; // Invoice not found
  public static final String HRBIL002 = "HRBIL002"; // Refund already processed

  // ─── Support ──────────────────────────────────────────────────────────
  public static final String HRSUP001 = "HRSUP001"; // Ticket not found
  public static final String HRSUP002 = "HRSUP002"; // Ticket already resolved

  // ─── Admin ────────────────────────────────────────────────────────────
  public static final String HRADM001 = "HRADM001"; // Rule change requires second approver

  // ─── Storage / S3 ─────────────────────────────────────────────────────
  public static final String HRS3001 = "HRS3001"; // S3 upload / download failed
  public static final String HRS3002 = "HRS3002"; // Pre-signed URL generation failed
}
