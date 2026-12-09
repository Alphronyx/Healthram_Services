/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.order.controller;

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
import com.healthram.domain.order.entity.Order;
import com.healthram.domain.order.service.OrderService;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** TODO: Add place-order, payment, and tracking endpoints when flow is confirmed. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/orders")
@RequiredArgsConstructor
@Tag(name = "Order", description = "Order placement, payment and tracking")
public class OrderController {

  private final OrderService orderService;

  @GetMapping
  public ResponseEntity<ApiResponse<List<Order>>> getMyOrders(Authentication authentication) {
    var patientId = UUID.fromString(authentication.getName());
    return ResponseEntity.ok(
        ApiResponse.ok("Orders retrieved", orderService.findAllByPatientId(patientId)));
  }

  @GetMapping("/{id}")
  public ResponseEntity<ApiResponse<Order>> getById(@PathVariable UUID id) {
    return ResponseEntity.ok(ApiResponse.ok("Order retrieved", orderService.findById(id)));
  }
}
