/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.openapi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springdoc.core.customizers.GlobalOperationCustomizer;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;

import com.healthram.common.exception.ErrorCode;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

/**
 * The OpenAPI 3.1 description of the API, served at {@code /v3/api-docs} with Swagger UI at {@code
 * /swagger-ui.html}.
 *
 * <p><b>Exposure.</b> Both are off unless {@code springdoc.api-docs.enabled} and {@code
 * springdoc.swagger-ui.enabled} are set: on in the {@code local} and {@code test} profiles, forced
 * off in {@code prod}. Consumers of the production API get the document generated at build time
 * ({@code target/openapi/openapi.json}, written by {@code OpenApiContractTest}) instead.
 *
 * <p><b>Errors.</b> Every operation documents its error responses from {@link ErrorCode}: the
 * standard ones are added automatically and endpoint-specific ones come from {@link ApiErrors}.
 * Each lists the error codes with an example body, so clients can branch on {@code errorCode}.
 *
 * <p><b>Descriptions.</b> Javadoc of controllers and DTOs in {@code com.healthram.domain} becomes
 * the operation and schema descriptions (therapi-runtime-javadoc), so write it for API consumers.
 */
@Configuration
public class OpenApiConfig {

  /** Name of the bearer-token scheme referenced by {@code @SecurityRequirement}. */
  public static final String BEARER_AUTH = "bearerAuth";

  /** Media type of every error response. */
  static final String PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON_VALUE;

  private static final String PROBLEM_SCHEMA_REF = "#/components/schemas/Problem";

  /**
   * Describes the API, its bearer-token authentication and the shared error model.
   *
   * @param contextPath the servlet context path, used as the relative server URL
   * @param buildProperties build information, for the document version; absent when run from an IDE
   *     without a Maven build
   * @param springDocProperties springdoc settings, for the OpenAPI version
   * @return the OpenAPI model
   */
  @Bean
  public OpenAPI healthRamOpenApi(
      @Value("${server.servlet.context-path:}") String contextPath,
      ObjectProvider<BuildProperties> buildProperties,
      SpringDocConfigProperties springDocProperties) {
    var version =
        buildProperties.stream().map(BuildProperties::getVersion).findFirst().orElse("dev");
    var components =
        new Components()
            .addSecuritySchemes(
                BEARER_AUTH,
                new SecurityScheme()
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("JWT")
                    .description(
                        "Access token from a sign-in or refresh endpoint, sent as"
                            + " `Authorization: Bearer <token>`"));
    ModelConverters.getInstance(springDocProperties.isOpenapi31())
        .readAll(new AnnotatedType(ProblemResponse.class))
        .forEach(components::addSchemas);

    return new OpenAPI()
        .info(
            new Info()
                .title("HealthRam API")
                .version(version)
                .description(
                    """
                    Chronic medicine delivery platform.

                    **Authentication.** Sign in through a patient or staff endpoint, then send \
                    the access token as `Authorization: Bearer <token>`. Refresh it before it \
                    expires with `POST /v1/auth/token/refresh`.

                    **Errors.** Every error is an RFC 9457 `application/problem+json` body. \
                    Branch on `errorCode`, never on `detail`, which is localized \
                    (`Accept-Language`).

                    **Rate limits.** A `429` response carries a `Retry-After` header in seconds.
                    """)
                .contact(new Contact().name("HealthRam Engineering"))
                .license(new License().name("Proprietary")))
        // Relative URL: correct behind any host, load balancer or API gateway.
        .servers(List.of(new Server().url(StringUtils.hasText(contextPath) ? contextPath : "/")))
        .components(components);
  }

  /**
   * Adds the documented error responses to every operation: the standard errors (see {@link
   * ApiErrors}) plus those the endpoint lists in {@link ApiErrors}, grouped by HTTP status, each
   * with its error codes and an example body.
   *
   * @param messageSource the error messages, for the descriptions and examples
   * @return the customizer
   */
  @Bean
  public GlobalOperationCustomizer errorResponses(MessageSource messageSource) {
    return (operation, handlerMethod) -> {
      var errors = new LinkedHashSet<ErrorCode>();
      var declared = handlerMethod.getMethodAnnotation(ApiErrors.class);
      if (declared != null) {
        errors.addAll(Arrays.asList(declared.value()));
      }
      errors.addAll(standardErrors(operation));

      Map<HttpStatus, List<ErrorCode>> byStatus =
          errors.stream()
              .collect(
                  Collectors.groupingBy(
                      ErrorCode::status, TreeMap::new, Collectors.toCollection(ArrayList::new)));
      byStatus.forEach(
          (status, codes) ->
              operation
                  .getResponses()
                  .putIfAbsent(
                      String.valueOf(status.value()), errorResponse(status, codes, messageSource)));
      return operation;
    };
  }

  private static Set<ErrorCode> standardErrors(Operation operation) {
    var errors = new LinkedHashSet<ErrorCode>();
    if (operation.getRequestBody() != null) {
      errors.add(ErrorCode.VALIDATION_FAILED);
      errors.add(ErrorCode.MALFORMED_REQUEST);
    } else if (operation.getParameters() != null && !operation.getParameters().isEmpty()) {
      errors.add(ErrorCode.VALIDATION_FAILED);
    }
    if (operation.getSecurity() != null && !operation.getSecurity().isEmpty()) {
      errors.add(ErrorCode.AUTHENTICATION_REQUIRED);
      errors.add(ErrorCode.ACCESS_DENIED);
    }
    errors.add(ErrorCode.INTERNAL_ERROR);
    return errors;
  }

  private static ApiResponse errorResponse(
      HttpStatus status, List<ErrorCode> codes, MessageSource messageSource) {
    var description = new StringBuilder(status.getReasonPhrase());
    var examples = new LinkedHashMap<String, Example>();
    for (var code : codes) {
      var message = message(code, messageSource);
      description
          .append("\n- `")
          .append(code.code())
          .append("` ")
          .append(code.name())
          .append(": ")
          .append(message);
      examples.put(code.name(), new Example().summary(code.code()).value(example(code, message)));
    }
    var mediaType =
        new io.swagger.v3.oas.models.media.MediaType()
            .schema(new Schema<>().$ref(PROBLEM_SCHEMA_REF))
            .examples(examples);
    var response =
        new ApiResponse()
            .description(description.toString())
            .content(new Content().addMediaType(PROBLEM_JSON, mediaType));
    if (status == HttpStatus.TOO_MANY_REQUESTS) {
      response.addHeaderObject(
          HttpHeaders.RETRY_AFTER,
          new Header().description("Seconds to wait before retrying").schema(new IntegerSchema()));
    }
    return response;
  }

  private static Map<String, Object> example(ErrorCode code, String message) {
    var body = new LinkedHashMap<String, Object>();
    body.put("type", "urn:healthram:error:" + code.code());
    body.put("title", code.name());
    body.put("status", code.status().value());
    body.put("detail", message);
    body.put("errorCode", code.code());
    body.put("timestamp", "2026-01-01T10:15:30Z");
    if (code == ErrorCode.VALIDATION_FAILED) {
      body.put("violations", List.of(Map.of("field", "mobileNumber", "message", "is invalid")));
    }
    return body;
  }

  private static String message(ErrorCode code, MessageSource messageSource) {
    var template = messageSource.getMessage(code.messageKey(), null, code.name(), Locale.ENGLISH);
    // Placeholders such as {0} are filled at runtime; show a neutral value in the docs.
    return template == null ? code.name() : template.replaceAll("\\{\\d+}", "n");
  }
}
