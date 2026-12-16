/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.generator.EventType;

import com.healthram.common.util.PhoneNumbers;
import com.healthram.domain.patient.dto.request.AddressRequest;
import com.healthram.domain.patient.dto.response.GeoLocationResponse;
import com.healthram.domain.patient.enums.AddressLabel;
import com.healthram.domain.patient.enums.LocationSource;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.address}: a delivery address. Exactly one live default per patient once any is
 * saved. The PIN code has no foreign key: an unserved area is allowed here and flagged at checkout.
 * Removing an address keeps the row (past orders point at it) and sets {@link #deletedAt}.
 */
@Entity
@Table(schema = "patient", name = "address")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Address {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID patientId;

  @Column(nullable = false)
  private AddressLabel label;

  /** The words shown, for example "Ravi (son)"; {@code null} to show the label. */
  private String labelName;

  @Column(nullable = false)
  private String recipientName;

  @Column(nullable = false)
  private String recipientMobile;

  @Column(nullable = false)
  private String line1;

  private String area;

  private String landmark;

  @Column(nullable = false)
  private String city;

  @Column(nullable = false)
  private String state;

  @Column(nullable = false)
  private String pincode;

  @Column(nullable = false)
  private boolean isDefault;

  /** Degrees north; with {@link #longitude}, or neither. */
  private BigDecimal latitude;

  /** Degrees east. */
  private BigDecimal longitude;

  /** The phone's accuracy radius in metres, if known. */
  @Column(name = "location_accuracy_m")
  private Integer locationAccuracyM;

  /** {@code gps} or {@code map_pin}. */
  private String locationSource;

  @Generated(event = EventType.INSERT)
  @Column(insertable = false, updatable = false)
  private Instant createdAt;

  @Generated(event = {EventType.INSERT, EventType.UPDATE})
  @Column(insertable = false, updatable = false)
  private Instant updatedAt;

  private Instant deletedAt;

  /**
   * Creates a delivery address.
   *
   * @param patientId the patient
   * @param request the address entered
   * @param defaultRecipientName who receives the parcel when the request names no one
   * @param defaultRecipientMobile who the delivery person calls when the request gives no number,
   *     in E.164 form
   * @param state the state: from our PIN code list, or as entered
   * @param isDefault {@code true} for the default address
   * @return the new, unsaved address
   */
  public static Address create(
      UUID patientId,
      AddressRequest request,
      String defaultRecipientName,
      String defaultRecipientMobile,
      String state,
      boolean isDefault) {
    var address = new Address();
    address.patientId = patientId;
    address.isDefault = isDefault;
    address.apply(request, defaultRecipientName, defaultRecipientMobile, state);
    return address;
  }

  /**
   * Replaces the address with what was entered on the edit form. The default flag is unchanged.
   *
   * @param request the address entered
   * @param defaultRecipientName who receives the parcel when the request names no one
   * @param defaultRecipientMobile the number to use when the request gives none, in E.164 form
   * @param state the state: from our PIN code list, or as entered
   */
  public void update(
      AddressRequest request,
      String defaultRecipientName,
      String defaultRecipientMobile,
      String state) {
    apply(request, defaultRecipientName, defaultRecipientMobile, state);
  }

  /**
   * Makes this the default address, or stops it being the default. The caller keeps exactly one
   * default per patient.
   *
   * @param value {@code true} to make it the default
   */
  public void markDefault(boolean value) {
    this.isDefault = value;
  }

  /**
   * Removes the address from the patient's list. The row is kept for past orders.
   *
   * @param now the time of removal
   */
  public void remove(Instant now) {
    this.isDefault = false;
    this.deletedAt = now;
  }

  private void apply(
      AddressRequest request,
      String defaultRecipientName,
      String defaultRecipientMobile,
      String state) {
    label = request.labelOrDefault();
    labelName = stripToNull(request.labelName());
    var name = stripToNull(request.recipientName());
    recipientName = name == null ? defaultRecipientName : name;
    recipientMobile =
        request.recipientMobile() == null
            ? defaultRecipientMobile
            : PhoneNumbers.require(request.recipientMobile());
    line1 = request.line1().strip();
    area = request.area().strip();
    landmark = stripToNull(request.landmark());
    city = request.city().strip();
    this.state = state;
    pincode = request.pincode();
    var location = request.location();
    if (location == null) {
      latitude = null;
      longitude = null;
      locationAccuracyM = null;
      locationSource = null;
    } else {
      // 6 decimals is about 10 cm: more is noise from the phone.
      latitude = BigDecimal.valueOf(location.latitude()).setScale(6, RoundingMode.HALF_UP);
      longitude = BigDecimal.valueOf(location.longitude()).setScale(6, RoundingMode.HALF_UP);
      locationAccuracyM = location.accuracyMeters();
      locationSource = location.source().dbValue();
    }
  }

  private static String stripToNull(String value) {
    return value == null || value.isBlank() ? null : value.strip();
  }

  /**
   * Returns the saved position, if the patient gave one.
   *
   * @return the position
   */
  public Optional<GeoLocationResponse> location() {
    if (latitude == null || longitude == null) {
      return Optional.empty();
    }
    return Optional.of(
        new GeoLocationResponse(
            latitude.doubleValue(),
            longitude.doubleValue(),
            locationAccuracyM,
            LocationSource.valueOf(locationSource.toUpperCase(Locale.ROOT))));
  }
}
