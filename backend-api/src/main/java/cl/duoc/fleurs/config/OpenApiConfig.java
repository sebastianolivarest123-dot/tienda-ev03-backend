package cl.duoc.fleurs.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("API Tienda Online - Les fleurs de Nicole")
                .version("1.0.0")
                .description(
                    "Backend API RESTful versionada (/api/v1) para la florería online Les fleurs de Nicole. "
                        + "Incluye autenticación stateless con JWT y refresh token, control estricto de acceso "
                        + "basado en roles (ADMIN, VENDEDOR, CLIENTE), gestión de catálogo (categorías y productos), "
                        + "administración de usuarios y emisión/gestión de boletas."
                )
                .contact(new Contact()
                    .name("Les fleurs de Nicole - Duoc UC")
                    .email("admin@duocuc.cl")))
            .servers(List.of(
                new Server()
                    .url("http://localhost:8080")
                    .description("Servidor Local / Contenedor Docker")
            ))
            .components(new Components()
                .addSecuritySchemes(BEARER_SCHEME_NAME, new SecurityScheme()
                    .name(BEARER_SCHEME_NAME)
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("JWT")
                    .description("Ingrese el token de acceso JWT (sin el prefijo 'Bearer ').")));
    }
}
