/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

/**
 * A data request in the compliance team's list.
 *
 * @param request the request
 * @param uhid the patient's HealthRam number
 * @param patientName the patient's name
 */
public record DataRequestAdminResponse(
    DataRequestResponse request, String uhid, String patientName) {

  /** Returns a description without personal data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "DataRequestAdminResponse[" + request + ", uhid=" + uhid + "]";
  }
}
