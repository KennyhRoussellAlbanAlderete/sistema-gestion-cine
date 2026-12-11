package com.cinema.sale.config;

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
 * Reglas de acceso por rol de sale-service. La validación del JWT la hace el filtro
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
                .requestMatchers("/api/sales/reports/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/sales", "/api/sales/cashier/*").hasAnyRole("ADMIN", "CASHIER")
                // Los clientes pagan en línea: la venta web la emite payment-service con la clave interna
                .requestMatchers(HttpMethod.POST, "/api/sales/web").hasRole("INTERNAL")
                .requestMatchers(HttpMethod.POST, "/api/sales").hasAnyRole("CASHIER", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/sales/*/cancel").hasAnyRole("ADMIN", "CASHIER")
                .requestMatchers(HttpMethod.DELETE, "/api/sales/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .exceptionHandling(e -> e
                .authenticationEntryPoint(RespuestasSeguridad.noAutenticado())
                .accessDeniedHandler(RespuestasSeguridad.accesoDenegado()))
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
