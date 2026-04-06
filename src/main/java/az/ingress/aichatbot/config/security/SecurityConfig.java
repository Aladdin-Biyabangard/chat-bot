package az.ingress.aichatbot.config.security;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;


@EnableWebSecurity
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final TraceFilter traceFilter;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final CustomUserDetailsService userDetailsService;

    @Value("${frontend.url}")
    String FRONTEND_URL;

    @Value("${course.url}")
    String COURSE_URL;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(corsConfigurer -> corsConfigurer.configurationSource(request -> {
                    CorsConfiguration config = new CorsConfiguration();
                    config.setAllowedOrigins(List.of(FRONTEND_URL, COURSE_URL));
                    config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
                    config.setAllowedHeaders(List.of("*"));
                    config.setAllowCredentials(true);
                    config.setMaxAge(3600L);
                    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
                    source.registerCorsConfiguration("/**", config);
                    return config;
                }))
                .csrf(AbstractHttpConfigurer::disable)
                .addFilterBefore(traceFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(jwtAuthenticationFilter, TraceFilter.class)
                .authorizeHttpRequests(authorize -> {
                    // Health endpoint is public for uptime checks/load balancers.
                    authorize.requestMatchers("/actuator/health", "/actuator/health/**").permitAll();

                    // PUBLIC
                    for (ApiEndpoint endpoint : ApiEndpoint.values()) {
                        if (List.of(endpoint.getSecurityLevels()).contains(ApiSecurityLevel.PUBLIC)) {
                            if (endpoint.getHttpMethod() == null) {
                                authorize.requestMatchers(endpoint.getPathPattern()).permitAll();
                            } else {
                                authorize.requestMatchers(endpoint.getHttpMethod(), endpoint.getPathPattern()).permitAll();
                            }
                        }
                    }

                    // ROLE BASED
                    for (ApiEndpoint endpoint : ApiEndpoint.values()) {
                        List<ApiSecurityLevel> levels = List.of(endpoint.getSecurityLevels());

                        if (!levels.contains(ApiSecurityLevel.PUBLIC)) {
                            String[] roles = levels.stream()
                                    .map(Enum::name)
                                    .toArray(String[]::new);

                            if (endpoint.getHttpMethod() == null) {
                                authorize.requestMatchers(endpoint.getPathPattern()).hasAnyRole(roles);
                            } else {
                                authorize.requestMatchers(endpoint.getHttpMethod(), endpoint.getPathPattern()).hasAnyRole(roles);
                            }
                        }
                    }

                    authorize.anyRequest().authenticated();
                })

                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) ->
                                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, authException.getMessage())
                        )
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                response.sendError(HttpServletResponse.SC_FORBIDDEN, accessDeniedException.getMessage())
                        )
                )
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(HttpSecurity http, PasswordEncoder passwordEncoder)
            throws Exception {
        AuthenticationManagerBuilder authenticationManagerBuilder = http.getSharedObject(AuthenticationManagerBuilder.class);
        authenticationManagerBuilder.userDetailsService(userDetailsService).passwordEncoder(passwordEncoder);
        return authenticationManagerBuilder.build();
    }


    @Bean
    public static PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
