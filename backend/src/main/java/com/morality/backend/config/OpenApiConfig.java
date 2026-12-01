
package com.morality.backend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI moralityOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Morality API")
                        .version("1.0.0")
                        .description(
                            "REST API for the Morality interactive narrative platform."
                        ));
    }
}
