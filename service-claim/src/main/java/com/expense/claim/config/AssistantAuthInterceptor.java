package com.expense.claim.config;

import com.expense.common.result.Result;
import com.expense.common.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * Resolves the authenticated user for every {@code /claim/assistant/**} request.
 *
 * <p>The gateway ({@code JwtAuthGlobalFilter}) validates the token but forwards the
 * request unchanged — it adds no user header. So service-claim re-parses the very
 * same {@code Authorization: Bearer <token>} header with the shared {@link JwtUtil}
 * and stashes the employee id (the JWT subject) as a request attribute. Controllers
 * read it via {@code @RequestAttribute}, which guarantees the assistant history is
 * always scoped to the caller and never to an id taken from the request body.
 *
 * <p>The gateway already answers unauthenticated calls with a real {@code 401}; this
 * interceptor is the second, in-service boundary: a direct hit that bypasses the
 * gateway is rejected with {@code 401} too, so no unprotected path can ever read or
 * write someone's conversation.
 */
@Component
@RequiredArgsConstructor
public class AssistantAuthInterceptor implements HandlerInterceptor {

    /** Request attribute holding the authenticated user id (JWT subject). */
    public static final String USER_ID_ATTRIBUTE = "authUserId";

    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String token = JwtUtil.resolveToken(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (token != null && JwtUtil.validate(token)) {
            request.setAttribute(USER_ID_ATTRIBUTE, JwtUtil.getEmpId(token));
            return true;
        }
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(
                Result.fail(HttpStatus.UNAUTHORIZED.value(), "Missing or invalid Authorization token")));
        return false;
    }
}
