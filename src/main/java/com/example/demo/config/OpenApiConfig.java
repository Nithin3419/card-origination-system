package com.example.demo.config;

import com.example.demo.exception.ApiError;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger / OpenAPI documentation setup (UI at {@code /swagger-ui.html}).
 *
 * <p>Besides the API title and description, it documents the shared {@link ApiError} body and adds
 * the generic error responses (400 on every operation that takes input, 500 on every operation).
 * Endpoint-specific codes (404, 409) are declared with {@code @ApiResponse} on the controller methods.
 */
@Configuration
public class OpenApiConfig {

    private static final String ERROR_SCHEMA_NAME = "ApiError";
    private static final String JSON = "application/json";

    @Bean
    public OpenAPI creditCardOriginationOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Automated Credit Card Origination API")
                .version("1.0.0")
                .description("Submit a credit card application, receive an instant decision, "
                        + "and activate the issued virtual card with a PIN. "
                        + "Every error uses the body {\"status\":400,\"error\":\"Bad Request\",\"message\":\"...\"}."));
    }

    @Bean
    public OpenApiCustomizer standardErrorResponsesCustomizer() {
        return openApi -> {
            registerErrorSchema(openApi);
            Content errorContent = new Content().addMediaType(JSON,
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + ERROR_SCHEMA_NAME)));

            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().values().forEach(pathItem -> pathItem.readOperations().forEach(operation -> {
                if (operation.getResponses() == null) {
                    operation.setResponses(new ApiResponses());
                }
                boolean takesInput = operation.getRequestBody() != null
                        || (operation.getParameters() != null && !operation.getParameters().isEmpty());
                if (takesInput) {
                    operation.getResponses().computeIfAbsent("400", code -> new ApiResponse()
                            .description("Validation failed or the JSON body is malformed")
                            .content(errorContent));
                }
                operation.getResponses().computeIfAbsent("500", code -> new ApiResponse()
                        .description("Unexpected server error")
                        .content(errorContent));
            }));
        };
    }

    private static void registerErrorSchema(OpenAPI openApi) {
        if (openApi.getComponents() == null) {
            openApi.setComponents(new Components());
        }
        Components components = openApi.getComponents();
        if (components.getSchemas() == null || !components.getSchemas().containsKey(ERROR_SCHEMA_NAME)) {
            ModelConverters.getInstance(true).read(ApiError.class).forEach(components::addSchemas);
        }
    }
}