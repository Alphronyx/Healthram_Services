/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.enums;

/** How proofs that a request comes from the genuine app are used ({@code ATTESTATION_MODE}). */
public enum AttestationMode {
  /** Proofs are not read. */
  OFF,
  /** Proofs are checked and the results recorded, but no request is refused. */
  MONITOR,
  /** A request without a valid proof is refused. */
  ENFORCE
}
