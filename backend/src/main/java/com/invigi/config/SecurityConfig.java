package com.invigi.config;

import com.invigi.security.AiKeyFilter;
import com.invigi.security.JwtAuthFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final AiKeyFilter aiKeyFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter, AiKeyFilter aiKeyFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.aiKeyFilter = aiKeyFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login").permitAll()
                        .requestMatchers("/api/ai/**").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/api/users/**").hasRole("ADMIN")
                        .requestMatchers("/api/activity-logs/**").hasRole("ADMIN")
                        .requestMatchers("/api/dashboard/admin").hasRole("ADMIN")
                        .requestMatchers("/api/dashboard/proctor").hasRole("PROCTOR")
                        .requestMatchers(HttpMethod.POST, "/api/classrooms/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/classrooms/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/classrooms/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/cameras/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/cameras/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/cameras/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/sessions/start").hasRole("PROCTOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/sessions/*/end").hasRole("PROCTOR")
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, ex) ->
                                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required"))
                        .accessDeniedHandler((request, response, ex) ->
                                writeError(response, HttpServletResponse.SC_FORBIDDEN, "You are not allowed to access this resource")))
                .addFilterBefore(aiKeyFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private static void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"success\":false,\"message\":\"" + message + "\",\"data\":null}");
    }
}
