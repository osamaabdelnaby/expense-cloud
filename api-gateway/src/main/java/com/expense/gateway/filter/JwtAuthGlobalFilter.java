package com.expense.gateway.filter;

import com.expense.common.result.Result;
import com.expense.common.util.JwtUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Global JWT gatekeeper. Validates {@code Authorization: Bearer <token>} on every
 * protected route and rejects with {@code 401} when the token is missing/invalid.
 */
@Component
public class JwtAuthGlobalFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthGlobalFilter.class);

    /** Public paths that never require a token. */
    private static final List<String> WHITELIST = List.of(
            "/service-employee/auth/login",
            "/service-claim/uploads/",
            "/actuator"
    );

    private final ObjectMapper objectMapper;

    public JwtAuthGlobalFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // 1) Always bypass CORS preflight — it carries no credentials and must not be challenged.
        ServerHttpRequest request = exchange.getRequest();
        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return chain.filter(exchange);
        }

        // 2) Whitelisted public / health paths.
        String path = request.getURI().getPath();
        if (isWhitelisted(path)) {
            return chain.filter(exchange);
        }

        // 3) Every other route requires a valid Bearer token.
        String token = JwtUtil.resolveToken(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
        if (token == null || !JwtUtil.validate(token)) {
            log.debug("Rejecting unauthenticated request: {} {}", request.getMethod(), path);
            return unauthorized(exchange, "Missing or invalid Authorization token");
        }
        return chain.filter(exchange);
    }

    private boolean isWhitelisted(String path) {
        return WHITELIST.stream().anyMatch(path::startsWith);
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(
                    Result.fail(HttpStatus.UNAUTHORIZED.value(), message));
        } catch (JsonProcessingException e) {
            body = ("{\"code\":401,\"msg\":\"" + message + "\",\"data\":null}")
                    .getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = response.bufferFactory().wrap(body);
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        // Run before the routing filters so unauthenticated calls never reach a provider.
        return -100;
    }
}
