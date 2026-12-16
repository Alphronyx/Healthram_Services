/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import com.healthram.domain.consent.enums.ConsentKind;

/**
 * The kinds of message on screen 5.4, "What to send, and where", with the rules each one follows.
 *
 * <p>OTPs and safety alerts are not here: they are always sent, on every channel needed, and the
 * patient cannot change them.
 */
public enum MessageType {

  /** Order and delivery updates: essential, so never off. */
  ORDER_UPDATES(true, false, ConsentKind.WHATSAPP_ORDER_UPDATES),
  /** Dose reminders: held during quiet hours. */
  DOSE_REMINDERS(false, true, ConsentKind.WHATSAPP_REMINDERS),
  /** Refill reminders: held during quiet hours. */
  REFILL_REMINDERS(false, true, ConsentKind.WHATSAPP_REMINDERS),
  /** Prescription status from the pharmacist: essential, so never off. */
  PRESCRIPTION_STATUS(true, false, ConsentKind.WHATSAPP_ORDER_UPDATES),
  /** Health tips and offers: marketing, so needs the marketing consent on any channel. */
  HEALTH_TIPS(false, true, ConsentKind.MARKETING);

  private final boolean essential;
  private final boolean heldInQuietHours;
  private final ConsentKind whatsAppConsent;

  MessageType(boolean essential, boolean heldInQuietHours, ConsentKind whatsAppConsent) {
    this.essential = essential;
    this.heldInQuietHours = heldInQuietHours;
    this.whatsAppConsent = whatsAppConsent;
  }

  /**
   * Whether the service depends on this message, so it cannot be turned off.
   *
   * @return {@code true} for order updates and prescription status
   */
  public boolean essential() {
    return essential;
  }

  /**
   * Whether this message waits until quiet hours end (unless it is a safety message).
   *
   * @return {@code true} for reminders, tips and offers
   */
  public boolean heldInQuietHours() {
    return heldInQuietHours;
  }

  /**
   * The consent needed before this message may go by WhatsApp.
   *
   * @return the consent
   */
  public ConsentKind whatsAppConsent() {
    return whatsAppConsent;
  }

  /**
   * Whether this message is marketing, which needs the marketing consent on any channel.
   *
   * @return {@code true} for health tips and offers
   */
  public boolean marketing() {
    return this == HEALTH_TIPS;
  }
}
