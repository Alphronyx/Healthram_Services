/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.order.enums;

/** Order lifecycle status (screens 3.6–3.11). */
public enum OrderStatus {
  PLACED,
  ACCEPTED_BY_PHARMACY,
  BEING_PACKED,
  OUT_FOR_DELIVERY,
  DELIVERED,
  CANCELLED,
  PART_DELIVERED
}
