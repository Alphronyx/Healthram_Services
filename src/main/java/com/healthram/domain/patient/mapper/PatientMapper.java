/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.mapper;

import com.healthram.domain.patient.dto.response.PatientProfileResponse;
import com.healthram.domain.patient.entity.Patient;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

/** MapStruct mapper for the Patient domain. */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface PatientMapper {

  PatientProfileResponse toResponse(Patient patient);
}
