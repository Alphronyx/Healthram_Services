/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import com.healthram.domain.patient.dto.response.PatientProfileResponse;
import com.healthram.domain.patient.entity.Patient;

/** MapStruct mapper for the Patient domain. */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface PatientMapper {

  PatientProfileResponse toResponse(Patient patient);
}
