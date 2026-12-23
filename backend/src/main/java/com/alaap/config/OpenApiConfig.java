package com.alaap.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI alaapOpenApi() {
        final String userScheme = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("Alaap API")
                        .version("1.0.0")
                        .description("Private identity-based real-time messaging, E2EE chat, QR connection, and WebRTC signaling API. Zero email/phone required."))
                .addSecurityItem(new SecurityRequirement().addList(userScheme))
                .components(new Components()
                        .addSecuritySchemes(userScheme, new SecurityScheme()
                                .name(userScheme)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
