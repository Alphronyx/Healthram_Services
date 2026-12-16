/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** {@code ref.pincode_service_area}: whether HealthRam delivers to a PIN code, and how. */
@Entity
@Table(schema = "ref", name = "pincode_service_area")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PincodeServiceArea {

  @Id private String pincode;

  @Column(nullable = false)
  private String city;

  @Column(nullable = false)
  private String state;

  @Column(nullable = false)
  private boolean isServiceable;

  @Column(nullable = false)
  private boolean expressAvailable;

  @Column(nullable = false)
  private boolean coldChainAvailable;

  @Generated(event = {EventType.INSERT, EventType.UPDATE})
  @Column(insertable = false, updatable = false)
  private Instant updatedAt;

  /**
   * Creates a PIN code that was not in the list.
   *
   * @param pincode the 6-digit PIN code
   * @return the new row, still to be {@linkplain #update updated}
   */
  public static PincodeServiceArea create(String pincode) {
    var area = new PincodeServiceArea();
    area.pincode = pincode;
    return area;
  }

  /**
   * Sets where the PIN code is and how we deliver there.
   *
   * @param city the city
   * @param state the state
   * @param serviceable whether we deliver there
   * @param expressAvailable whether express delivery runs there
   * @param coldChainAvailable whether cold-chain items can go there
   */
  public void update(
      String city,
      String state,
      boolean serviceable,
      boolean expressAvailable,
      boolean coldChainAvailable) {
    this.city = city;
    this.state = state;
    this.isServiceable = serviceable;
    this.expressAvailable = expressAvailable;
    this.coldChainAvailable = coldChainAvailable;
  }
}
