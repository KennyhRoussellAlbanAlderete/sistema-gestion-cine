package com.cinema.payment.config;

import com.cinema.common.security.JwtAuthenticationFilter;
import com.cinema.common.security.RespuestasSeguridad;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Los clientes pagan lo suyo; el admin ve todos los pagos y destraba los atascados.
 * El webhook es público porque lo llama Mercado Pago: su contenido no se cree, se consulta a la API.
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
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.POST, "/api/payments/webhooks/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/payments/proveedor").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/payments").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/payments/*/reintentar").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/payments", "/api/payments/*/simulador").hasRole("CLIENT")
                .requestMatchers(HttpMethod.PUT, "/api/payments/*/cancel").hasRole("CLIENT")
                .requestMatchers(HttpMethod.GET, "/api/payments/*").authenticated()
                .anyRequest().denyAll()
            )
            .exceptionHandling(e -> e
                .authenticationEntryPoint(RespuestasSeguridad.noAutenticado())
                .accessDeniedHandler(RespuestasSeguridad.accesoDenegado()))
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
