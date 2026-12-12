/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.response;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * One page of a list, in a stable JSON shape (Spring Data's own {@code Page} JSON is not a stable
 * API).
 *
 * @param items the items on this page
 * @param page the page number, from 0
 * @param size the page size asked for
 * @param totalItems the number of items on all pages
 * @param totalPages the number of pages
 * @param <T> the item type
 */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

  /** Largest page size a client may ask for. */
  public static final int MAX_SIZE = 100;

  /** Makes the item list immutable. */
  public PageResponse {
    items = List.copyOf(items);
  }

  /**
   * Converts a Spring Data page.
   *
   * @param page the page
   * @param mapper converts each item
   * @param <S> the source item type
   * @param <T> the response item type
   * @return the response
   */
  public static <S, T> PageResponse<T> of(Page<S> page, Function<S, T> mapper) {
    return new PageResponse<>(
        page.getContent().stream().map(mapper).toList(),
        page.getNumber(),
        page.getSize(),
        page.getTotalElements(),
        page.getTotalPages());
  }

  /**
   * Keeps a requested page size within 1 and {@link #MAX_SIZE}.
   *
   * @param requested the requested size
   * @return the size to use
   */
  public static int clampSize(int requested) {
    return Math.clamp(requested, 1, MAX_SIZE);
  }
}
