/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.generator.EventType;

import com.healthram.domain.patient.enums.FoodTiming;
import com.healthram.domain.patient.enums.MedicineSource;
import com.healthram.domain.patient.enums.VerificationStatus;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.self_reported_medicine}: a medicine the patient says they take (screen 1.11), from
 * the catalogue or as written, with when and how much. It stays "not checked yet" until a
 * pharmacist confirms it; once a verified prescription covers it, {@code superseded_by_line} points
 * at the pharmacist's line, which replaces it.
 *
 * <p>The details are fixed once written: a change is a new row and the old one is removed, so the
 * history of what the patient said stays.
 */
@Entity
@Table(schema = "patient", name = "self_reported_medicine")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SelfReportedMedicine {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID patientId;

  @Column(updatable = false)
  private UUID medicineId;

  @Column(updatable = false)
  private String nameWritten;

  @Column(nullable = false, updatable = false)
  private boolean takesMorning;

  @Column(nullable = false, updatable = false)
  private boolean takesAfternoon;

  @Column(nullable = false, updatable = false)
  private boolean takesNight;

  @Column(updatable = false)
  private FoodTiming foodTiming;

  @Column(nullable = false, updatable = false)
  private BigDecimal doseQuantity;

  @Column(nullable = false, updatable = false)
  private MedicineSource source;

  @Column(nullable = false)
  private VerificationStatus verification;

  private UUID verifiedBy;

  private Instant verifiedAt;

  private UUID supersededByLine;

  @Column(updatable = false)
  private UUID addedBy;

  @Generated(event = EventType.INSERT)
  @Column(insertable = false, updatable = false)
  private Instant createdAt;

  private Instant removedAt;

  /**
   * Records a medicine as reported by the patient or someone acting for them. Exactly one of {@code
   * medicineId} and {@code nameWritten} is given.
   *
   * @param patientId who takes it
   * @param medicineId the medicine from the catalogue, or {@code null} for a typed name
   * @param nameWritten the typed name, or {@code null} for a catalogue medicine
   * @param dose when and how much
   * @param source how it was added
   * @param addedBy the login that added it
   * @return the new medicine, not checked yet
   */
  public static SelfReportedMedicine report(
      UUID patientId,
      UUID medicineId,
      String nameWritten,
      Dose dose,
      MedicineSource source,
      UUID addedBy) {
    if ((medicineId == null) == (nameWritten == null)) {
      throw new IllegalArgumentException("exactly one of medicineId and nameWritten");
    }
    var medicine = new SelfReportedMedicine();
    medicine.patientId = patientId;
    medicine.medicineId = medicineId;
    medicine.nameWritten = nameWritten;
    medicine.takesMorning = dose.morning();
    medicine.takesAfternoon = dose.afternoon();
    medicine.takesNight = dose.night();
    medicine.foodTiming = dose.foodTiming();
    medicine.doseQuantity = dose.quantity();
    medicine.source = source;
    medicine.verification = VerificationStatus.PATIENT_REPORTED;
    medicine.addedBy = addedBy;
    return medicine;
  }

  /**
   * Returns when and how much, as recorded.
   *
   * @return the dose
   */
  public Dose dose() {
    return new Dose(takesMorning, takesAfternoon, takesNight, foodTiming, doseQuantity);
  }

  /**
   * Reports whether the patient's side may change or take back this medicine: only while nobody has
   * checked it and no prescription has replaced it.
   *
   * @return {@code true} if still the patient's own report
   */
  public boolean isPatientReported() {
    return verification == VerificationStatus.PATIENT_REPORTED && supersededByLine == null;
  }

  /**
   * Reports whether the patient still sees this medicine as theirs: not ruled out and not replaced
   * by a prescription line.
   *
   * @return {@code true} if current
   */
  public boolean isCurrent() {
    return verification != VerificationStatus.REFUTED && supersededByLine == null;
  }

  /**
   * Takes the medicine off the patient's list; the row stays for the history.
   *
   * @param now when
   */
  public void remove(Instant now) {
    removedAt = now;
  }

  /**
   * When and how much a medicine is taken.
   *
   * @param morning taken in the morning
   * @param afternoon taken in the afternoon
   * @param night taken at night
   * @param foodTiming before or after food, or {@code null} if not said
   * @param quantity the amount each time, in the medicine's unit; 0.5 is half a tablet
   */
  public record Dose(
      boolean morning,
      boolean afternoon,
      boolean night,
      FoodTiming foodTiming,
      BigDecimal quantity) {

    /** Normalises the amount, so that 1 and 1.00 are the same dose. */
    public Dose {
      if (quantity == null || quantity.signum() <= 0) {
        throw new IllegalArgumentException("quantity must be positive");
      }
      quantity = quantity.stripTrailingZeros();
      if (quantity.scale() < 0) {
        quantity = quantity.setScale(0);
      }
    }

    /**
     * Returns the Indian dose pattern, morning-afternoon-night: {@code 1-0-1}, {@code 0.5-0-0}.
     *
     * @return the pattern
     */
    public String pattern() {
      var amount = quantity.toPlainString();
      return slot(morning, amount) + "-" + slot(afternoon, amount) + "-" + slot(night, amount);
    }

    private static String slot(boolean taken, String amount) {
      return taken ? amount : "0";
    }
  }
}
