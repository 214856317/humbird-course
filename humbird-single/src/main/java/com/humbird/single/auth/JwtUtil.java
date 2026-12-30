package com.humbird.single.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 签发与校验（ADR-02）。
 * 双 Token：accessToken 短时效随请求携带；refreshToken 长时效只用于换发新 Token。
 */
@Component
public class JwtUtil {

    public static final String CLAIM_TYPE = "type";
    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";

    private final SecretKey key;
    private final long accessTtlMs;
    private final long refreshTtlMs;

    public JwtUtil(@Value("${humbird.jwt.secret}") String secret,
                   @Value("${humbird.jwt.access-ttl-minutes}") long accessTtlMinutes,
                   @Value("${humbird.jwt.refresh-ttl-days}") long refreshTtlDays) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtlMs = accessTtlMinutes * 60 * 1000;
        this.refreshTtlMs = refreshTtlDays * 24 * 60 * 60 * 1000;
    }

    /** 签发 Token：userId 存进 subject，type 区分双 Token 用途 */
    public String issue(Long userId, String type, String roles) {
        long ttl = TYPE_REFRESH.equals(type) ? refreshTtlMs : accessTtlMs;
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim(CLAIM_TYPE, type)
                .claim("roles", roles == null ? "" : roles)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + ttl))
                .signWith(key)
                .compact();
    }

    /** 校验签名与有效期；无效或过期返回 null，由调用方决定业务提示 */
    public Claims parse(String token) {
        try {
            return Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(token).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }
}
