/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.delivery.controller;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.constant.AppConstants;
import com.healthram.common.response.ApiResponse;
import com.healthram.domain.delivery.service.DeliveryService;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping(AppConstants.API_V1 + "/deliveries")
@RequiredArgsConstructor
@Tag(name = "Delivery", description = "Delivery tracking and OTP confirmation")
public class DeliveryController {

  private final DeliveryService deliveryService;

  @PostMapping("/orders/{orderId}/confirm")
  public ResponseEntity<ApiResponse<Void>> confirmDelivery(
      @PathVariable UUID orderId, @RequestParam String otp) {
    deliveryService.confirmDelivery(orderId, otp);
    return ResponseEntity.ok(ApiResponse.ok("Delivery confirmed", null));
  }
}
