package com.thomasgreg.ecommerce.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

	private static final String BEARER = "bearer-jwt";

	private static final String PROBLEM = "Problem";

	@Bean
	OpenAPI openApi() {
		return new OpenAPI()
			.info(new Info().title("E-commerce API").version("v1")
				.description("Products, inventory and orders (challenge PRT-232)."))
			.components(new Components()
				.addSecuritySchemes(BEARER,
					new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
			.addSecurityItem(new SecurityRequirement().addList(BEARER));
	}

	/** Every operation can fail with an RFC 9457 problem; documenting it once keeps generated clients honest. */
	@Bean
	OpenApiCustomizer problemResponses() {
		return openApi -> {
			// springdoc rebuilds components from the controllers, so this schema has to be added here, not on the bean.
			openApi.getComponents().addSchemas(PROBLEM, problemSchema());
			openApi.getPaths().values().forEach(path -> path.readOperations().forEach(operation -> {
				if (operation.getResponses().get("default") == null) {
					operation.getResponses().addApiResponse("default", new ApiResponse()
						.description("Error (RFC 9457 problem details). `code` is a stable machine-readable identifier.")
						.content(new Content().addMediaType("application/problem+json",
							new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM)))));
				}
			}));
		};
	}

	private static Schema<?> problemSchema() {
		ObjectSchema fieldError = new ObjectSchema();
		fieldError.addProperty("field", new StringSchema());
		fieldError.addProperty("message", new StringSchema());
		return new ObjectSchema()
			.addProperty("type", new StringSchema())
			.addProperty("title", new StringSchema())
			.addProperty("status", new IntegerSchema())
			.addProperty("detail", new StringSchema())
			.addProperty("instance", new StringSchema())
			.addProperty("code", new StringSchema().description("Stable error code, e.g. insufficient_stock"))
			.addProperty("requestId", new StringSchema().description("Correlates with the server logs and the audit trail"))
			.addProperty("errors", new io.swagger.v3.oas.models.media.ArraySchema().items(fieldError));
	}

}
