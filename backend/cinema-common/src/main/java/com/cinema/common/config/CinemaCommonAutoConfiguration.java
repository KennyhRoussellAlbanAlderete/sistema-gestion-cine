package com.cinema.common.config;

import com.cinema.common.security.JwtAuthenticationFilter;
import com.cinema.common.security.JwtValidator;
import com.cinema.common.web.CommonExceptionAdvice;
import com.cinema.common.web.FeignExceptionAdvice;
import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Configuración que reciben automáticamente los microservicios que dependen de
 * cinema-common: validador JWT, filtro de autenticación, manejo de errores y,
 * si usan Feign, el interceptor que propaga el token y la clave interna.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Import(CommonExceptionAdvice.class)
public class CinemaCommonAutoConfiguration {

    @Bean
    public JwtValidator jwtValidator(@Value("${jwt.secret}") String secret) {
        return new JwtValidator(secret);
    }

    @Bean
    public JwtAuthenticationFilter cinemaJwtFilter(JwtValidator validator,
                                                   @Value("${internal.api-key:}") String claveInterna) {
        return new JwtAuthenticationFilter(validator, claveInterna);
    }

    /** El filtro solo debe correr dentro de la cadena de Spring Security, no dos veces. */
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> cinemaJwtFilterRegistration(JwtAuthenticationFilter f) {
        FilterRegistrationBean<JwtAuthenticationFilter> r = new FilterRegistrationBean<>(f);
        r.setEnabled(false);
        return r;
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "feign.RequestInterceptor")
    @Import(FeignExceptionAdvice.class)
    static class FeignConfig {

        /**
         * Propaga el JWT del usuario y agrega la clave interna en las llamadas Feign.
         * En tareas programadas (sin petición HTTP) solo viaja la clave interna.
         */
        @Bean
        public RequestInterceptor cinemaFeignInterceptor(@Value("${internal.api-key:}") String claveInterna) {
            return template -> {
                if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                    String auth = attrs.getRequest().getHeader("Authorization");
                    if (auth != null) {
                        template.header("Authorization", auth);
                    }
                }
                if (!claveInterna.isBlank()) {
                    template.header(JwtAuthenticationFilter.CABECERA_INTERNA, claveInterna);
                }
            };
        }
    }
}
