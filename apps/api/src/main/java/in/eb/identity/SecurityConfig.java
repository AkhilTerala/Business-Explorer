package in.eb.identity;

import in.eb.Problems;
import org.springframework.core.env.Environment;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.*;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
@EnableScheduling
class SecurityConfig {
    @Bean
    SecurityFilterChain routes(HttpSecurity http, SessionStore sessions, Environment environment) throws Exception {
        return http
            // PostgreSQL owns session state. Never create a parallel servlet session.
            .sessionManagement(policy -> policy.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(headers -> headers
                .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
                .contentSecurityPolicy(policy -> policy.policyDirectives(
                    "default-src 'none'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'; sandbox")))
            .requestCache(cache -> cache.disable())
            .logout(logout -> logout.disable())
            .addFilterBefore(new LoadSession(sessions), CsrfFilter.class)
            .csrf(csrf -> csrf.csrfTokenRepository(new SessionTokens())
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler() {
                    @Override public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken token) {
                        return request.getHeader(token.getHeaderName());
                    }
                }))
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers(HttpMethod.GET, "/api/v1/health/live", "/api/v1/health/ready").permitAll();
                if (environment.matchesProfiles("local")) {
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/local/inbox").anonymous();
                }
                auth
                .requestMatchers(HttpMethod.GET, "/api/v1/opportunities", "/api/v1/opportunities/*",
                        "/api/v1/businesses/*", "/api/v1/localities", "/api/v1/session").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/otp/challenges", "/api/v1/auth/otp/verify").anonymous()
                .requestMatchers(HttpMethod.DELETE, "/api/v1/session").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/me").hasAnyRole("SEEKER","OWNER","ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/me").hasAnyRole("SEEKER","OWNER","ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/me/businesses", "/api/v1/businesses/*/management",
                        "/api/v1/businesses/*/verification-requests").hasAnyRole("SEEKER","OWNER","ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/businesses", "/api/v1/businesses/*/evidence",
                        "/api/v1/businesses/*/verification-requests").hasAnyRole("SEEKER","OWNER","ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/businesses/*/management").hasAnyRole("SEEKER","OWNER","ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/admin/metrics").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/admin/verification-requests",
                        "/api/v1/admin/verification-requests/*", "/api/v1/admin/evidence/*/content").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/admin/verification-requests/*/decision").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/businesses/*/opportunities",
                        "/api/v1/opportunities/*/management").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/businesses/*/opportunities").authenticated()
                .requestMatchers(HttpMethod.PATCH, "/api/v1/opportunities/*/management").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/opportunities/*/submit", "/api/v1/opportunities/*/close").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/admin/opportunities", "/api/v1/admin/opportunities/*").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/admin/opportunities/*/decision", "/api/v1/admin/opportunities/*/close").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/me/saved-opportunities").hasRole("SEEKER")
                .requestMatchers(HttpMethod.PUT, "/api/v1/me/saved-opportunities/*").hasRole("SEEKER")
                .requestMatchers(HttpMethod.DELETE, "/api/v1/me/saved-opportunities/*").hasRole("SEEKER")
                .requestMatchers(HttpMethod.GET, "/api/v1/me/applications", "/api/v1/opportunities/*/application-preview").hasRole("SEEKER")
                .requestMatchers(HttpMethod.POST, "/api/v1/opportunities/*/applications").hasRole("SEEKER")
                .requestMatchers(HttpMethod.GET, "/api/v1/applications/*", "/api/v1/opportunities/*/applications",
                        "/api/v1/me/notifications", "/api/v1/me/notifications/summary").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/applications/*/status-changes").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/v1/me/notifications/*/read", "/api/v1/me/notifications/read").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/applications/*/contact").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/applications/*/contact-consent").hasRole("SEEKER")
                .requestMatchers(HttpMethod.PUT, "/api/v1/applications/*/contact-consent").hasRole("SEEKER")
                .requestMatchers(HttpMethod.DELETE, "/api/v1/applications/*/contact-consent").hasRole("SEEKER")
                .requestMatchers(HttpMethod.PUT, "/api/v1/applications/*/outcome-confirmations/me").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/v1/reports").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/me/reports").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/v1/admin/reports", "/api/v1/admin/reports/*",
                        "/api/v1/admin/businesses/*").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/admin/reports/*/resolve",
                        "/api/v1/admin/businesses/*/suspend").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/admin/accounts", "/api/v1/admin/accounts/*",
                        "/api/v1/admin/audit-events").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/admin/accounts/*/status-changes").hasRole("ADMIN")
                .anyRequest().denyAll();
            })
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((req, res, ex) -> Problems.denied(res,
                    req.getRequestURI().matches("/api/v1/(me(/.*)?|session|businesses(/.*)?|opportunities/.*|applications/.*|reports|admin/(accounts|audit-events|reports|businesses|metrics|evidence|verification-requests|opportunities)(/.*)?)") ? 401 : 403))
                .accessDeniedHandler((req, res, ex) -> Problems.denied(res, 403)))
            .build();
    }

    private static class LoadSession extends OncePerRequestFilter {
        private final SessionStore store;
        LoadSession(SessionStore store) { this.store = store; }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            // Probes must remain usable with a stale cookie during a database outage.
            if ("GET".equals(request.getMethod()) &&
                    ("/api/v1/health/live".equals(request.getRequestURI()) ||
                     "/api/v1/health/ready".equals(request.getRequestURI()))) {
                chain.doFilter(request, response);
                return;
            }
            var session = store.resolve(request);
            request.setAttribute(SessionStore.ATTRIBUTE, session);
            response.setHeader("Cache-Control", "no-store");
            if (session != null && session.user() != null) {
                var user = session.user();
                var roles = user.roles().stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
                SecurityContextHolder.getContext().setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(user, null, roles));
            }
            chain.doFilter(request, response);
        }
    }

    private static class SessionTokens implements CsrfTokenRepository {
        @Override public CsrfToken loadToken(HttpServletRequest request) {
            var session = (SessionStore.Session) request.getAttribute(SessionStore.ATTRIBUTE);
            return session == null ? null : token(session.csrf());
        }
        // Only session bootstrap and rotation issue persistent tokens. A missing session always fails a write.
        @Override public CsrfToken generateToken(HttpServletRequest request) {
            return token(UUID.randomUUID().toString());
        }
        @Override public void saveToken(CsrfToken token, HttpServletRequest request, HttpServletResponse response) {}
        private CsrfToken token(String value) {
            return new DefaultCsrfToken("X-CSRF-Token", "_csrf", value);
        }
    }
}
