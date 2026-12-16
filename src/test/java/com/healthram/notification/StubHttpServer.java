/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.notification;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpServer;

/**
 * A local stand-in for an SMS vendor's API: records the last request and answers with a set status
 * and JSON body.
 */
final class StubHttpServer implements AutoCloseable {

  private final HttpServer server;
  private final AtomicInteger requests = new AtomicInteger();
  private volatile int status = 200;
  private volatile String response = "{}";
  private volatile String method;
  private volatile String path;
  private volatile Map<String, String> query = Map.of();
  private volatile Map<String, String> form = Map.of();
  private volatile Map<String, String> headers = Map.of();

  StubHttpServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/",
        exchange -> {
          requests.incrementAndGet();
          method = exchange.getRequestMethod();
          path = exchange.getRequestURI().getPath();
          query = decode(exchange.getRequestURI().getRawQuery());
          form =
              decode(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          var received = new LinkedHashMap<String, String>();
          exchange
              .getRequestHeaders()
              .forEach((name, values) -> received.put(name.toLowerCase(), values.getFirst()));
          headers = received;
          var bytes = response.getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().add("Content-Type", "application/json");
          exchange.sendResponseHeaders(status, bytes.length);
          exchange.getResponseBody().write(bytes);
          exchange.close();
        });
    server.start();
  }

  private static Map<String, String> decode(String encoded) {
    var values = new LinkedHashMap<String, String>();
    if (encoded == null || encoded.isEmpty()) {
      return values;
    }
    for (var pair : encoded.split("&")) {
      var at = pair.indexOf('=');
      var name = at < 0 ? pair : pair.substring(0, at);
      var value = at < 0 ? "" : pair.substring(at + 1);
      values.put(
          URLDecoder.decode(name, StandardCharsets.UTF_8),
          URLDecoder.decode(value, StandardCharsets.UTF_8));
    }
    return values;
  }

  /** Sets the next answers. */
  void answer(int status, String json) {
    this.status = status;
    this.response = json;
  }

  URI uri() {
    return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
  }

  int requests() {
    return requests.get();
  }

  String method() {
    return method;
  }

  String path() {
    return path;
  }

  Map<String, String> query() {
    return query;
  }

  Map<String, String> form() {
    return form;
  }

  /** The request headers, with lower-case names. */
  Map<String, String> headers() {
    return headers;
  }

  @Override
  public void close() {
    server.stop(0);
  }
}
