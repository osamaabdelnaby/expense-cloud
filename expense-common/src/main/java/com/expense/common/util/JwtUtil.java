package com.expense.common.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;

/**
 * Stateless JWT helper shared by the employee service (token issuance)
 * and the API gateway (token verification).
 */
public final class JwtUtil {

    /** HS256 requires a signing key of at least 256 bits (32 bytes). */
    private static final String SECRET = "expense-cloud-jwt-secret-key-for-hs256-please-change-in-prod";
    private static final Key SIGNING_KEY = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    /** Token validity: 24 hours. */
    private static final long EXPIRE_MILLIS = 24 * 60 * 60 * 1000L;

    private static final String CLAIM_EMP_CODE = "empCode";
    private static final String CLAIM_ROLE = "role";
    private static final String BEARER_PREFIX = "Bearer ";

    private JwtUtil() {
    }

    /**
     * Issues a signed token. The employee id is stored as the subject;
     * empCode and role are carried as custom claims.
     */
    public static String createToken(Long empId, String empCode, String role) {
        Date now = new Date();
        return Jwts.builder()
                .setSubject(String.valueOf(empId))
                .claim(CLAIM_EMP_CODE, empCode)
                .claim(CLAIM_ROLE, role)
                .setIssuedAt(now)
                .setExpiration(new Date(now.getTime() + EXPIRE_MILLIS))
                .signWith(SIGNING_KEY, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * Parses and verifies a token, returning its claims.
     *
     * @throws JwtException if the signature or expiry is invalid
     */
    public static Claims parseToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(SIGNING_KEY)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public static boolean validate(String token) {
        try {
            parseToken(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public static Long getEmpId(String token) {
        return Long.valueOf(parseToken(token).getSubject());
    }

    public static String getEmpCode(String token) {
        return parseToken(token).get(CLAIM_EMP_CODE, String.class);
    }

    public static String getRole(String token) {
        return parseToken(token).get(CLAIM_ROLE, String.class);
    }

    /**
     * Extracts the raw token from an {@code Authorization: Bearer <token>} header.
     *
     * @return the token, or {@code null} when the header is absent/malformed
     */
    public static String resolveToken(String authorizationHeader) {
        if (authorizationHeader != null && authorizationHeader.startsWith(BEARER_PREFIX)) {
            return authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }
}
