package com.inventory.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.DecodingException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.Set;

/**
 * JWT oluşturma ve doğrulama. Token'ın "subject" alanında kullanıcının email adresi tutulur.
 * <p>
 * İmza anahtarını bilen herkes, istediği kullanıcı (yönetici dahil) adına geçerli token üretebilir.
 * Bu yüzden anahtarın varsayılan bir değeri yoktur: JWT_SECRET tanımlı değilse, zayıfsa veya daha önce
 * repoda yayımlanmış bir anahtarsa uygulama açılmaz.
 */
@Service
public class JwtService {

    private static final int MIN_KEY_BYTES = 32; // HS256 için en az 256 bit

    /** Eskiden application.properties'te varsayılan olarak duran, git geçmişinde herkese açık anahtar. */
    private static final Set<String> PUBLISHED_SECRETS = Set.of(
            "ZGV2LW9ubHktc2VjcmV0LWtleS1jaGFuZ2UtbWUtaW4tcHJvZHVjdGlvbi0xMjM0NTY="
    );

    private static final String HOW_TO_GENERATE =
            " Yeni bir anahtar üretip backend/.env dosyasına JWT_SECRET=... olarak yazın"
                    + " (Git Bash: openssl rand -base64 32).";

    private final SecretKey key;
    private final Duration expiration;

    public JwtService(@Value("${app.jwt.secret:}") String secret,
                      @Value("${app.jwt.expiration-minutes}") long expirationMinutes) {
        this.key = createKey(secret);
        this.expiration = Duration.ofMinutes(expirationMinutes);
    }

    static SecretKey createKey(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET tanımlı değil." + HOW_TO_GENERATE);
        }
        String trimmed = secret.trim();
        if (PUBLISHED_SECRETS.contains(trimmed)) {
            throw new IllegalStateException("JWT_SECRET, repoda herkese açık yayımlanmış eski geliştirme anahtarı;"
                    + " bu anahtarla herkes geçerli token üretebilir." + HOW_TO_GENERATE);
        }
        byte[] bytes;
        try {
            bytes = Decoders.BASE64.decode(trimmed);
        } catch (DecodingException e) {
            throw new IllegalStateException("JWT_SECRET geçerli bir Base64 metni değil." + HOW_TO_GENERATE);
        }
        if (bytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("JWT_SECRET çok kısa: " + (bytes.length * 8) + " bit, en az "
                    + (MIN_KEY_BYTES * 8) + " bit olmalı." + HOW_TO_GENERATE);
        }
        return Keys.hmacShaKeyFor(bytes);
    }

    public String generateToken(UserPrincipal user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.email())
                .claim("role", user.role().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expiration)))
                .signWith(key)
                .compact();
    }

    /**
     * Token geçerliyse içindeki email adresini döner; süresi dolmuş veya bozuksa boş döner.
     */
    public Optional<String> extractEmail(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.ofNullable(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
