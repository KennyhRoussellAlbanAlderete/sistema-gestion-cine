package com.cinema.gateway.security;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Rechaza con 401 cualquier petición que use un token cerrado con logout, antes de
 * llegar a los microservicios. Así el logout es efectivo en todo el sistema.
 */
@Component
public class TokenRevocadoFilter implements GlobalFilter, Ordered {

    private final TokensRevocados tokensRevocados;

    public TokenRevocadoFilter(TokensRevocados tokensRevocados) {
        this.tokensRevocados = tokensRevocados;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String auth = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth != null && auth.startsWith("Bearer ") && tokensRevocados.estaRevocado(auth.substring(7))) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
