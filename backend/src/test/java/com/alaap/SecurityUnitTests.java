package com.alaap;

import com.alaap.security.ConnectionCodeGenerator;
import com.alaap.security.JwtProperties;
import com.alaap.security.JwtService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityUnitTests {

    @Test
    void jwtSeparatesUserAndAdminSecretsAndIssuers() {
        JwtService jwt = new JwtService(new JwtProperties(
                "user-secret-key-value-at-least-32-bytes-long",
                "admin-secret-key-value-at-least-32-bytes-long",
                900,
                86400
        ));

        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        String userToken = jwt.generateUserAccessToken(userId, "alice", sessionId);
        String adminToken = jwt.generateAdminAccessToken(UUID.randomUUID(), "root", "SUPER_ADMIN");

        assertThat(jwt.parseUserToken(userToken)).isPresent();
        assertThat(jwt.parseAdminToken(userToken)).isEmpty();
        assertThat(jwt.parseAdminToken(adminToken)).isPresent();
        assertThat(jwt.parseUserToken(adminToken)).isEmpty();
    }

    @Test
    void generatedCodesAreReadableAndRecoveryCodesAreUnique() {
        ConnectionCodeGenerator gen = new ConnectionCodeGenerator();
        String code = gen.generateConnectionCode();
        String qr = gen.generateQrToken();
        List<String> recovery = gen.generateRecoveryCodes(8);

        assertThat(code).matches("^ALP-[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}$");
        assertThat(qr).startsWith("alaap_qr_").hasSizeGreaterThan(40);
        assertThat(recovery).hasSize(8).doesNotHaveDuplicates();
    }
}
