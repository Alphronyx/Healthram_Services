/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.healthram.common.audit.AuditableEntity;
import com.healthram.domain.patient.enums.AddressType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Delivery address for a patient. A patient may have multiple saved addresses. */
@Entity
@Table(name = "patient_addresses", schema = "healthram")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PatientAddress extends AuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "patient_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_patient_addresses_patients"))
  private Patient patient;

  @Enumerated(EnumType.STRING)
  @Column(name = "address_type", nullable = false, length = 20)
  @Builder.Default
  private AddressType addressType = AddressType.HOME;

  @Column(name = "house_flat_building", nullable = false, length = 300)
  private String houseFlatBuilding;

  @Column(name = "area_street", nullable = false, length = 300)
  private String areaStreet;

  @Column(name = "landmark", length = 200)
  private String landmark;

  @Column(name = "pin_code", nullable = false, length = 10)
  private String pinCode;

  @Column(name = "city", nullable = false, length = 100)
  private String city;

  @Column(name = "state", nullable = false, length = 100)
  private String state;

  @Column(name = "is_default")
  @Builder.Default
  private Boolean isDefault = false;

  @Column(name = "is_serviceable")
  @Builder.Default
  private Boolean isServiceable = true;
}
