/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

/** How a patient's ABHA was verified. Stored as {@code ref.abha_verification_method}. */
public enum AbhaVerificationMethod {
  /** OTP to the Aadhaar-linked mobile. */
  AADHAAR_OTP,
  /** OTP to the ABHA mobile. */
  MOBILE_OTP,
  /** Approved in the ABHA app. */
  ABHA_APP,
  /** Matched on demographic details. */
  DEMOGRAPHIC
}
