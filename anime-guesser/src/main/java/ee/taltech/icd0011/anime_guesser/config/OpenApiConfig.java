package ee.taltech.icd0011.anime_guesser.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI orderApiDefinition() {
        return new OpenAPI().info(new Info()
                .title("Anime Guesser API")
                .version("v1")
                .description("REST API for registering players and playing multiplayer anime opening guessing games."));
    }
}

