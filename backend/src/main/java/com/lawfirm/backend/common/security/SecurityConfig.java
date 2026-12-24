package com.lawfirm.backend.common.security;

import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.response.ErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Decides which routes need a signed-in user. Role checks sit on the controllers
 * ({@code @PreAuthorize}) and record-level checks in the services.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] PUBLIC_GET_ROUTES = {
            "/lawyers", "/lawyers/**",
            "/services", "/services/**",
            "/blogs", "/blogs/**",
            "/case-studies", "/case-studies/**",
            "/media/**", "/search",
    };

    private static final String[] PUBLIC_POST_ROUTES = {
            "/leads", "/chat-feedback",
            "/auth/login", "/auth/refresh", "/auth/logout",
            "/auth/forgot-password", "/auth/verify-reset-code", "/auth/reset-password",
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JsonMapper json,
                                                   Converter<Jwt, AbstractAuthenticationToken> jwtConverter) throws Exception {
        AuthenticationEntryPoint unauthorized = (request, response, ex) ->
                write(json, response, HttpStatus.UNAUTHORIZED, "unauthorized", "Bạn cần đăng nhập");
        AccessDeniedHandler forbidden = (request, response, ex) ->
                write(json, response, HttpStatus.FORBIDDEN, "access_denied", "Bạn không có quyền thực hiện thao tác này");
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // Actuator runs on its own port and exposes health/info only.
                        .requestMatchers("/actuator/health/**", "/actuator/health", "/actuator/info", "/error").permitAll()
                        // The handshake carries no token; StompAuthInterceptor checks it on CONNECT.
                        .requestMatchers("/ws").permitAll()
                        // Clients are not users: PortalSessionInterceptor checks their own cookie.
                        .requestMatchers("/portal/**").permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_POST_ROUTES).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_ROUTES).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter))
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                .exceptionHandling(e -> e.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden));
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(AppProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.security().allowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setAllowCredentials(true);
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // BCrypt per docs/03-nfr.md password-hashing requirement.
        return new BCryptPasswordEncoder();
    }

    private static void write(JsonMapper json, HttpServletResponse response, HttpStatus status, String error,
                              String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(json.writeValueAsString(new ErrorResponse(error, message, status.value())));
    }
}
