package com.cinema.snack.config;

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
 * Reglas de acceso por rol de snack-service. La validación del JWT la hace el filtro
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
                .requestMatchers(HttpMethod.GET, "/api/snacks", "/api/snacks/**").permitAll()
                .requestMatchers("/api/snacks", "/api/snacks/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/snack-orders").hasAnyRole("ADMIN", "CASHIER")
                .requestMatchers(HttpMethod.POST, "/api/snack-orders").hasAnyRole("CLIENT", "CASHIER", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/snack-orders/*/confirm").hasRole("INTERNAL")
                .requestMatchers(HttpMethod.DELETE, "/api/snack-orders/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .exceptionHandling(e -> e
                .authenticationEntryPoint(RespuestasSeguridad.noAutenticado())
                .accessDeniedHandler(RespuestasSeguridad.accesoDenegado()))
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
