/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

import java.util.List;
import java.util.UUID;

import com.healthram.common.security.Realm;
import com.healthram.domain.auth.enums.AccountStatus;
import com.healthram.domain.patient.dto.response.LinkedPatientResponse;

/**
 * The signed-in account: who they are, what they may do and, for consumers, whom they act for.
 *
 * @param accountId the account id
 * @param realm {@code CONSUMER} or {@code WORKFORCE}
 * @param displayName the name shown in the apps
 * @param signInId the masked mobile number (consumers) or e-mail address (staff)
 * @param languageCode the preferred language
 * @param status the account status
 * @param roles the live roles, as in the token
 * @param patients consumers only: the patients the account may act for, own record first
 */
public record MeResponse(
    UUID accountId,
    Realm realm,
    String displayName,
    String signInId,
    String languageCode,
    AccountStatus status,
    List<String> roles,
    List<LinkedPatientResponse> patients) {}
