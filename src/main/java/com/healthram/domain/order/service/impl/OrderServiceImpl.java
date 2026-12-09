/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.order.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.OrderException;
import com.healthram.domain.order.entity.Order;
import com.healthram.domain.order.repository.OrderRepository;
import com.healthram.domain.order.service.OrderService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

  private final OrderRepository orderRepository;

  @Override
  @Transactional(readOnly = true)
  public List<Order> findAllByPatientId(UUID patientId) {
    return orderRepository.findByPatientIdOrderByCreatedAtDesc(patientId);
  }

  @Override
  @Transactional(readOnly = true)
  public Order findById(UUID orderId) {
    return orderRepository
        .findById(orderId)
        .orElseThrow(() -> new OrderException("Order not found: " + orderId));
  }
}
