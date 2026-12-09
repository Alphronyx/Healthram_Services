/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.admin.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.domain.admin.service.AdminService;
import com.healthram.domain.order.repository.OrderRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

  private final OrderRepository orderRepository;

  @Override
  @Transactional(readOnly = true)
  public long countOrdersToday() {
    return orderRepository.count();
  }
}
