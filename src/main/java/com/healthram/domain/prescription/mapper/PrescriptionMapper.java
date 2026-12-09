/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.prescription.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import com.healthram.domain.prescription.dto.response.PrescriptionResponse;
import com.healthram.domain.prescription.entity.Prescription;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface PrescriptionMapper {

  @Mapping(target = "uploadedAt", source = "createdAt")
  PrescriptionResponse toResponse(Prescription prescription);
}
