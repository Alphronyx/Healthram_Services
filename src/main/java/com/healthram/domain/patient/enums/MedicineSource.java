/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

/** How a patient-reported medicine was added. Stored in {@code self_reported_medicine.source}. */
public enum MedicineSource {
  /** Searched or typed by the patient's side on 1.11. */
  TYPED,
  /** Read from a photo of the strip (not built yet). */
  STRIP_PHOTO,
  /** Read from a photo of an old prescription (not built yet). */
  OLD_RX_PHOTO,
  /** Told to the pharmacist on the call. */
  PHARMACIST_CALL
}
