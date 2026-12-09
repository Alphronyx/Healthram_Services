/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.support.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.healthram.common.audit.AuditableEntity;
import com.healthram.domain.support.enums.TicketCategory;
import com.healthram.domain.support.enums.TicketStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** TODO: Add full field set when DB schema is confirmed. */
@Entity
@Table(name = "support_tickets", schema = "healthram")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportTicket extends AuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "ticket_number", nullable = false, unique = true, length = 20)
  private String ticketNumber;

  @Column(name = "patient_id", nullable = false)
  private UUID patientId;

  @Column(name = "order_id")
  private UUID orderId;

  @Enumerated(EnumType.STRING)
  @Column(name = "category", nullable = false, length = 30)
  private TicketCategory category;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  @Builder.Default
  private TicketStatus status = TicketStatus.OPEN;

  @Column(name = "description", columnDefinition = "TEXT")
  private String description;
}
