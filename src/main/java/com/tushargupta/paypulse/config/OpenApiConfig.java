package com.tushargupta.paypulse.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI payPulseOpenApi() {
        final String schemeName = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("PayPulse Digital Wallet & Payment Gateway API")
                        .version("1.0.0")
                        .description("Spring Boot 3 + MySQL REST platform featuring ACID double-entry ledger, "
                                + "pessimistic concurrency locking, idempotent transfers, JWT auth, and third-party FX/webhook APIs.")
                        .contact(new Contact()
                                .name("Tushar Gupta")
                                .email("tusharguptacollege12@gmail.com")))
                .addSecurityItem(new SecurityRequirement().addList(schemeName))
                .components(new Components()
                        .addSecuritySchemes(schemeName, new SecurityScheme()
                                .name(schemeName)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
