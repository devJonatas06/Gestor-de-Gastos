package com.gastos.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Swagger só no perfil dev; o botão "Authorize" recebe o token de sessão. */
@Configuration
@Profile("dev")
public class OpenApiConfig {

    private static final String SCHEME = "sessionToken";

    @Bean
    OpenAPI openApi() {
        SecurityScheme token = new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                .in(SecurityScheme.In.HEADER).name(SessionTokenFilter.HEADER);
        return new OpenAPI()
                .info(new Info().title("Controle de Gastos API (local)").version("0.1.0"))
                .components(new Components().addSecuritySchemes(SCHEME, token))
                .addSecurityItem(new SecurityRequirement().addList(SCHEME));
    }
}
