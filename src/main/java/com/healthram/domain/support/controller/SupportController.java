/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.support.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.constant.AppConstants;
import com.healthram.common.response.ApiResponse;
import com.healthram.domain.support.entity.SupportTicket;
import com.healthram.domain.support.service.SupportTicketService;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping(AppConstants.API_V1 + "/support/tickets")
@RequiredArgsConstructor
@Tag(name = "Support", description = "Customer support ticket management")
public class SupportController {

  private final SupportTicketService supportTicketService;

  @GetMapping
  public ResponseEntity<ApiResponse<List<SupportTicket>>> getMyTickets(
      Authentication authentication) {
    var patientId = UUID.fromString(authentication.getName());
    return ResponseEntity.ok(
        ApiResponse.ok("Tickets retrieved", supportTicketService.findAllByPatientId(patientId)));
  }

  @GetMapping("/{id}")
  public ResponseEntity<ApiResponse<SupportTicket>> getById(@PathVariable UUID id) {
    return ResponseEntity.ok(ApiResponse.ok("Ticket retrieved", supportTicketService.findById(id)));
  }
}
