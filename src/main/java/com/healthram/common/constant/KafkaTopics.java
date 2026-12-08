/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.constant;

/**
 * All Kafka topic names used by HealthRam.
 *
 * <p>Format: {@code healthram.{domain}.{event}} – lowercase kebab-case.
 */
public final class KafkaTopics {

  private KafkaTopics() {}

  // ─── Auth ──────────────────────────────────────────────────────────────
  public static final String AUTH_OTP_REQUESTED = "healthram.auth.otp-requested";

  // ─── Prescription ─────────────────────────────────────────────────────
  public static final String PRESCRIPTION_UPLOADED = "healthram.prescription.uploaded";
  public static final String PRESCRIPTION_VERIFIED = "healthram.prescription.verified";
  public static final String PRESCRIPTION_REJECTED = "healthram.prescription.rejected";
  public static final String PRESCRIPTION_CLARIFICATION_NEEDED =
      "healthram.prescription.clarification-needed";

  // ─── Order ────────────────────────────────────────────────────────────
  public static final String ORDER_PLACED = "healthram.order.placed";
  public static final String ORDER_ACCEPTED = "healthram.order.accepted";
  public static final String ORDER_PACKED = "healthram.order.packed";
  public static final String ORDER_DISPATCHED = "healthram.order.dispatched";
  public static final String ORDER_DELIVERED = "healthram.order.delivered";
  public static final String ORDER_CANCELLED = "healthram.order.cancelled";
  public static final String ORDER_PART_DELIVERED = "healthram.order.part-delivered";

  // ─── Delivery ─────────────────────────────────────────────────────────
  public static final String DELIVERY_OTP_VERIFIED = "healthram.delivery.otp-verified";

  // ─── Notification ─────────────────────────────────────────────────────
  public static final String NOTIFICATION_SMS_REQUESTED = "healthram.notification.sms-requested";
  public static final String NOTIFICATION_WHATSAPP_REQUESTED =
      "healthram.notification.whatsapp-requested";
  public static final String NOTIFICATION_PUSH_REQUESTED = "healthram.notification.push-requested";

  // ─── Billing ──────────────────────────────────────────────────────────
  public static final String BILLING_REFUND_INITIATED = "healthram.billing.refund-initiated";

  // ─── Support ──────────────────────────────────────────────────────────
  public static final String SUPPORT_TICKET_RAISED = "healthram.support.ticket-raised";
}
