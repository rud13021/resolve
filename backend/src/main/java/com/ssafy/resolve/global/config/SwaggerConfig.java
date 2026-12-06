package com.ssafy.resolve.global.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import com.ssafy.resolve.global.auth.LoginMember;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI: http://localhost:8080/swagger-ui/index.html
 * 우측 상단 Authorize 버튼에 accessToken 을 넣으면 모든 요청에 Bearer 헤더가 붙는다.
 */
@Configuration
public class SwaggerConfig {

    private static final String JWT_SCHEME = "bearerAuth";

    static {
        // @LoginMember 파라미터는 토큰에서 주입되므로 Swagger 요청 파라미터에서 숨긴다.
        SpringDocUtils.getConfig().addAnnotationsToIgnore(LoginMember.class);
    }

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Re:Solve API")
                        .description("Re:Solve Spring Boot REST API (docs/api_spec.md 기준)")
                        .version("v1.0"))
                .addSecurityItem(new SecurityRequirement().addList(JWT_SCHEME))
                .components(new Components().addSecuritySchemes(JWT_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
