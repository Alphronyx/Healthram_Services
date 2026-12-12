/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.model;

import java.util.UUID;

/**
 * A staff sign-in between the password step and the authenticator step.
 *
 * @param accountId the account whose password was accepted
 * @param enrolment {@code true} if the staff member is setting up their authenticator now
 * @param pendingSecret for an enrolment: the new TOTP seed, encrypted; {@code null} otherwise
 */
public record MfaChallenge(UUID accountId, boolean enrolment, byte[] pendingSecret) {}
