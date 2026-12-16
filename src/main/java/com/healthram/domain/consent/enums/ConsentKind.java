/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.enums;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The consents HealthRam records, one per purpose (DPDP Act 2023). Mirrors the rows of {@code
 * consent.consent_type} that this application writes. Whether a consent is required is read from
 * the database, not from here.
 *
 * <p>Sign-up purposes are declared in the order screen 1.12 shows them.
 */
public enum ConsentKind {
  /** The Terms of Use; accepted with the Privacy Policy in one tick. */
  TERMS("terms", Group.LEGAL),
  /** The Privacy Policy. */
  PRIVACY("privacy", Group.LEGAL),
  /** Store my prescriptions securely for orders and refills. */
  HEALTH_DATA_PROCESSING("health_data_processing", Group.PURPOSE),
  /** Share my prescription with the pharmacy that prepares and delivers my order. */
  PHARMACY_SHARING("pharmacy_sharing", Group.PURPOSE),
  /** Share my payment details with the payment partner. */
  PAYMENT_PARTNER_SHARING("payment_partner_sharing", Group.PURPOSE),
  /** Dose and refill reminders on WhatsApp. */
  WHATSAPP_REMINDERS("whatsapp_reminders", Group.PURPOSE),
  /** Order updates on WhatsApp. */
  WHATSAPP_ORDER_UPDATES("whatsapp_order_updates", Group.PURPOSE),
  /** Health tips and offers. */
  MARKETING("marketing", Group.PURPOSE),
  /** An adult lets a family member or carer act for them (screen 1.16). */
  FAMILY_ACCESS("family_access", Group.RELATIONSHIP),
  /** A guardian consents for a patient under 18 (screen 1.16). */
  GUARDIAN_CONSENT("guardian_consent", Group.RELATIONSHIP);

  private enum Group {
    LEGAL,
    PURPOSE,
    RELATIONSHIP
  }

  private static final Set<ConsentKind> SIGN_UP_PURPOSES =
      Collections.unmodifiableSet(
          Arrays.stream(values())
              .filter(kind -> kind.group == Group.PURPOSE)
              .collect(Collectors.toCollection(() -> EnumSet.noneOf(ConsentKind.class))));

  private final String code;
  private final Group group;

  ConsentKind(String code, Group group) {
    this.code = code;
    this.group = group;
  }

  /**
   * Returns the {@code consent.consent_type} code.
   *
   * @return for example {@code pharmacy_sharing}
   */
  public String code() {
    return code;
  }

  /**
   * Reports whether the patient chooses this consent on the sign-up consents step.
   *
   * @return {@code true} for the purposes listed on screen 1.12
   */
  public boolean isSignUpPurpose() {
    return group == Group.PURPOSE;
  }

  /**
   * Returns the purposes of the sign-up consents step, in display order.
   *
   * @return an unmodifiable view, iterated in declaration order
   */
  public static Set<ConsentKind> signUpPurposes() {
    return SIGN_UP_PURPOSES;
  }
}
