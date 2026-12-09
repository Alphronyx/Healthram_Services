/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import com.healthram.common.audit.AuditableEntity;
import com.healthram.domain.patient.enums.Gender;
import com.healthram.domain.patient.enums.PatientStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** JPA entity representing a HealthRam patient. */
@Entity
@Table(name = "patients", schema = "healthram")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Patient extends AuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "mobile_number", nullable = false, unique = true, length = 15)
  private String mobileNumber;

  @Column(name = "full_name", length = 200)
  private String fullName;

  @Column(name = "date_of_birth")
  private LocalDate dateOfBirth;

  @Enumerated(EnumType.STRING)
  @Column(name = "gender", length = 20)
  private Gender gender;

  @Column(name = "email", length = 200)
  private String email;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  @Builder.Default
  private PatientStatus status = PatientStatus.ACTIVE;

  @Column(name = "language_preference", length = 10)
  @Builder.Default
  private String languagePreference = "en";

  @Column(name = "is_pregnant_or_breastfeeding")
  private Boolean isPregnantOrBreastfeeding;

  @Column(name = "is_whatsapp_opted")
  @Builder.Default
  private Boolean isWhatsappOpted = true;

  @Column(name = "is_marketing_opted")
  @Builder.Default
  private Boolean isMarketingOpted = false;

  @Column(name = "is_profile_complete")
  @Builder.Default
  private Boolean isProfileComplete = false;

  @OneToMany(
      mappedBy = "patient",
      cascade = CascadeType.ALL,
      fetch = FetchType.LAZY,
      orphanRemoval = true)
  @Builder.Default
  private List<PatientAddress> addresses = new ArrayList<>();
}
