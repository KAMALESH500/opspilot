package com.opspilot.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger UI: http://localhost:8080/swagger-ui.html (use "Authorize" with the token from /api/auth/login). */
@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI opsPilotOpenApi() {
        return new OpenAPI()
                .info(new Info().title("OpsPilot API").version("1.0.0")
                        .description("Intelligent IT Operations and Incident Management Platform"))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }
}
