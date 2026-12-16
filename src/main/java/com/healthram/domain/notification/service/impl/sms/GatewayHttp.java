/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl.sms;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** The HTTP client every gateway uses: the JDK client with connect and read timeouts. */
final class GatewayHttp {

  private GatewayHttp() {}

  /**
   * Returns a client builder for a vendor's API.
   *
   * @param baseUrl the vendor's API address
   * @param timeout the connect and read timeout
   * @return the builder, to add authentication
   */
  static RestClient.Builder restClient(URI baseUrl, Duration timeout) {
    var requestFactory =
        new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(timeout).build());
    requestFactory.setReadTimeout(timeout);
    return RestClient.builder().baseUrl(baseUrl.toString()).requestFactory(requestFactory);
  }
}
