package com.cinema.ticket.config;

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
 * Reglas de acceso por rol de ticket-service. La validación del JWT la hace el filtro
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
                // Mapa de asientos público: solo devuelve los asientos ocupados, sin datos de clientes
                .requestMatchers(HttpMethod.GET, "/api/tickets/showing/*/seats").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/tickets").hasAnyRole("ADMIN", "CASHIER", "DOORMAN")
                .requestMatchers(HttpMethod.GET, "/api/tickets/showing/*").hasAnyRole("ADMIN", "CASHIER", "INTERNAL")
                .requestMatchers(HttpMethod.POST, "/api/tickets").hasAnyRole("CLIENT", "CASHIER", "ADMIN")
                // Transiciones que solo dispara otro microservicio (venta y control de acceso)
                .requestMatchers(HttpMethod.PUT, "/api/tickets/*/activate", "/api/tickets/*/use").hasRole("INTERNAL")
                .requestMatchers(HttpMethod.DELETE, "/api/tickets/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .exceptionHandling(e -> e
                .authenticationEntryPoint(RespuestasSeguridad.noAutenticado())
                .accessDeniedHandler(RespuestasSeguridad.accesoDenegado()))
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
