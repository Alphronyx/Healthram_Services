/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.care.service;

import java.util.List;
import java.util.UUID;

import com.healthram.domain.care.entity.DoseSchedule;

/** TODO: Implement full dose-response flow (MVP1B). */
public interface DoseService {

  List<DoseSchedule> getTodaysDoses(UUID patientId);
}
