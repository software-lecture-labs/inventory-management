package com.inventory.security;

import com.inventory.model.Role;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String VALID_SECRET = secretOf((byte) 7);
    private static final String OTHER_SECRET = secretOf((byte) 9);

    private static String secretOf(byte fill) {
        byte[] bytes = new byte[32];
        Arrays.fill(bytes, fill);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static UserPrincipal admin() {
        return new UserPrincipal(1L, "admin@test.com", "Sistem Yöneticisi", "hash", Role.ADMIN, true, false);
    }

    @Test
    void refusesToStartWithoutSecret() {
        assertThatThrownBy(() -> new JwtService("", 60))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET tanımlı değil");
        assertThatThrownBy(() -> new JwtService(null, 60))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusesThePreviouslyPublishedDefaultSecret() {
        assertThatThrownBy(() -> new JwtService(
                "ZGV2LW9ubHktc2VjcmV0LWtleS1jaGFuZ2UtbWUtaW4tcHJvZHVjdGlvbi0xMjM0NTY=", 60))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("herkese açık");
    }

    @Test
    void refusesShortOrMalformedSecret() {
        String sixteenBytes = Base64.getEncoder().encodeToString("0123456789abcdef".getBytes());
        assertThatThrownBy(() -> new JwtService(sixteenBytes, 60))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("128 bit");
        assertThatThrownBy(() -> new JwtService("bu-base64-değil!", 60))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Base64");
    }

    @Test
    void acceptsTokenSignedWithSameSecret() {
        JwtService jwt = new JwtService(VALID_SECRET, 60);
        assertThat(jwt.extractEmail(jwt.generateToken(admin()))).contains("admin@test.com");
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        String forged = new JwtService(OTHER_SECRET, 60).generateToken(admin());
        assertThat(new JwtService(VALID_SECRET, 60).extractEmail(forged)).isEmpty();
    }
}
