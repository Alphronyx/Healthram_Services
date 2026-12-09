/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.care.entity;

import java.time.LocalTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.healthram.common.audit.AuditableEntity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** TODO: Add full field set when DB schema is confirmed (MVP1B). */
@Entity
@Table(name = "dose_schedules", schema = "healthram")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoseSchedule extends AuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "patient_id", nullable = false)
  private UUID patientId;

  @Column(name = "medicine_id", nullable = false)
  private UUID medicineId;

  @Column(name = "medicine_name", nullable = false, length = 300)
  private String medicineName;

  @Column(name = "reminder_time")
  private LocalTime reminderTime;

  @Column(name = "is_active")
  @Builder.Default
  private Boolean isActive = true;
}
