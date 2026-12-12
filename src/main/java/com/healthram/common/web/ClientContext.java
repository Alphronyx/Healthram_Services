/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.web;

import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpHeaders;

/**
 * Network details of the client making a request, used for rate limiting and security audit logs.
 *
 * <p>The IP address is {@link HttpServletRequest#getRemoteAddr()}. Behind a load balancer it is the
 * real client IP only because {@code server.forward-headers-strategy=native} makes Tomcat trust
 * {@code X-Forwarded-For} from internal proxies alone; never read that header directly, as any
 * client can forge it.
 *
 * @param ipAddress the client IP address
 * @param userAgent the {@code User-Agent} header, truncated; may be empty
 */
public record ClientContext(String ipAddress, String userAgent) {

  private static final int MAX_USER_AGENT_LENGTH = 256;
  private static final Pattern UNSAFE_LOG_CHARACTERS = Pattern.compile("[\\p{Cntrl}\"\\\\]");

  /**
   * Captures the client details of a request.
   *
   * <p>The {@code User-Agent} is client-controlled, so control characters, quotes and backslashes
   * are replaced to prevent forged log lines (CWE-117).
   *
   * @param request the current request
   * @return the client context
   */
  public static ClientContext from(HttpServletRequest request) {
    var userAgent = request.getHeader(HttpHeaders.USER_AGENT);
    if (userAgent == null) {
      userAgent = "";
    } else if (userAgent.length() > MAX_USER_AGENT_LENGTH) {
      userAgent = userAgent.substring(0, MAX_USER_AGENT_LENGTH);
    }
    userAgent = UNSAFE_LOG_CHARACTERS.matcher(userAgent).replaceAll("_");
    return new ClientContext(request.getRemoteAddr(), userAgent);
  }
}
