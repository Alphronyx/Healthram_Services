/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.admin.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.constant.AppConstants;
import com.healthram.common.response.ApiResponse;
import com.healthram.domain.admin.service.AdminService;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Admin console endpoints – operations overview. TODO: Secure with admin role check. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/admin")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Operations overview and admin control plane")
public class AdminController {

  private final AdminService adminService;

  @GetMapping("/overview")
  public ResponseEntity<ApiResponse<Map<String, Object>>> getOverview() {
    var data = Map.<String, Object>of("ordersToday", adminService.countOrdersToday());
    return ResponseEntity.ok(ApiResponse.ok("Overview retrieved", data));
  }
}
