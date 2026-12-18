package in.eb;

import in.eb.discovery.Problems;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {
    @Bean
    SecurityFilterChain publicReads(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/api/v1/opportunities", "/api/v1/opportunities/*",
                        "/api/v1/businesses/*", "/api/v1/localities").permitAll()
                .anyRequest().denyAll())
            .requestCache(cache -> cache.disable())
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((req, res, ex) -> Problems.forbidden(res))
                .accessDeniedHandler((req, res, ex) -> Problems.forbidden(res)))
            .build();
    }
}
