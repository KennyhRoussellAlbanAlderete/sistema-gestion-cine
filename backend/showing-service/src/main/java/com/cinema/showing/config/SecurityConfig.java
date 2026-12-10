package com.cinema.showing.config;

import com.cinema.common.security.RespuestasSeguridad;
import jakarta.servlet.DispatcherType;
import com.cinema.common.security.JwtAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Reglas de acceso por rol de showing-service. La validación del JWT la hace el filtro
 * compartido de cinema-common; las reglas de propiedad (un cliente solo ve lo suyo)
 * se aplican en la capa de servicio.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationFilter jwtFilter) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Los reenvíos internos a /error no llevan el JWT: no deben pedir autenticación otra vez
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                // Las plantillas de programación son internas de la administración
                .requestMatchers("/api/showings/programaciones", "/api/showings/programaciones/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/showings", "/api/showings/**").permitAll()
                // Solo ticket-service (llamada interna) reserva o libera asientos
                .requestMatchers(HttpMethod.PUT, "/api/showings/*/reserve-seat", "/api/showings/*/release-seat")
                    .hasRole("INTERNAL")
                .anyRequest().hasRole("ADMIN")
            )
            .exceptionHandling(e -> e
                .authenticationEntryPoint(RespuestasSeguridad.noAutenticado())
                .accessDeniedHandler(RespuestasSeguridad.accesoDenegado()))
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
