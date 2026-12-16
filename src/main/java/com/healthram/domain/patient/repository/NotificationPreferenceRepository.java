/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.patient.entity.NotificationPreference;

/** Reads and writes {@code patient.notification_preference}, keyed by patient. */
public interface NotificationPreferenceRepository
    extends JpaRepository<NotificationPreference, UUID> {}
