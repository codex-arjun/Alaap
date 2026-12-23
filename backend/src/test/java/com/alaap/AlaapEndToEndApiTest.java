package com.alaap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AlaapEndToEndApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper mapper;

    private JsonNode postJson(String url, Object body, String bearer) throws Exception {
        var req = post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body));
        if (bearer != null) req.header("Authorization", "Bearer " + bearer);
        MvcResult res = mockMvc.perform(req).andReturn();
        assertThat(res.getResponse().getStatus())
                .as("POST %s returned %s: %s", url, res.getResponse().getStatus(), res.getResponse().getContentAsString())
                .isBetween(200, 299);
        return mapper.readTree(res.getResponse().getContentAsString());
    }

    private JsonNode getJson(String url, String bearer) throws Exception {
        var req = get(url);
        if (bearer != null) req.header("Authorization", "Bearer " + bearer);
        MvcResult res = mockMvc.perform(req).andReturn();
        assertThat(res.getResponse().getStatus())
                .as("GET %s returned %s: %s", url, res.getResponse().getStatus(), res.getResponse().getContentAsString())
                .isBetween(200, 299);
        return mapper.readTree(res.getResponse().getContentAsString());
    }

    @Test
    void fullUserConnectionMessagingCallingAndAdminMetadataFlow() throws Exception {
        // 1. Register Alice & Bob without email or phone
        JsonNode aliceReg = postJson("/api/v1/auth/register", Map.of(
                "fullName", "Alice Rahman",
                "age", 27,
                "gender", "Female",
                "username", "alice_test",
                "password", "StrongPass!123"
        ), null);
        String aliceToken = aliceReg.at("/data/accessToken").asText();
        String aliceRefresh = aliceReg.at("/data/refreshToken").asText();
        String aliceQr = aliceReg.at("/data/user/qrToken").asText();
        String aliceCode = aliceReg.at("/data/user/connectionCode").asText();
        String aliceId = aliceReg.at("/data/user/id").asText();
        String aliceRecovery = aliceReg.at("/data/recoveryCodes/0").asText();
        assertThat(aliceReg.at("/data/recoveryCodes").size()).isEqualTo(8);

        JsonNode bobReg = postJson("/api/v1/auth/register", Map.of(
                "fullName", "Bob Karim",
                "age", 29,
                "gender", "Male",
                "username", "bob_test",
                "password", "StrongPass!456"
        ), null);
        String bobToken = bobReg.at("/data/accessToken").asText();
        String bobId = bobReg.at("/data/user/id").asText();

        // 2. Verify age and gender are hidden by default on QR lookup
        JsonNode lookupQr = getJson("/api/v1/connections/lookup/qr?token=" + aliceQr, bobToken);
        assertThat(lookupQr.at("/data/username").asText()).isEqualTo("alice_test");
        assertThat(lookupQr.at("/data/age").isMissingNode() || lookupQr.at("/data/age").isNull()).isTrue();
        assertThat(lookupQr.at("/data/gender").isMissingNode() || lookupQr.at("/data/gender").isNull()).isTrue();

        // Also works via human-readable connection code
        JsonNode lookupCode = getJson("/api/v1/connections/lookup/code/" + aliceCode, bobToken);
        assertThat(lookupCode.at("/data/id").asText()).isEqualTo(aliceId);

        // QR PNG renders cleanly
        mockMvc.perform(get("/api/v1/users/me/qr-code.png").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        // 3. Cannot start direct chat before connection accepted
        mockMvc.perform(post("/api/v1/conversations/direct")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("targetUserId", aliceId))))
                .andExpect(status().isForbidden());

        // 4. Send & accept connection request
        JsonNode reqNode = postJson("/api/v1/connections/requests", Map.of(
                "targetUserId", aliceId,
                "source", "QR",
                "note", "Hi Alice!"
        ), bobToken);
        String requestId = reqNode.at("/data/id").asText();

        // Duplicate request must be rejected
        mockMvc.perform(post("/api/v1/connections/requests")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("targetUserId", aliceId, "source", "CODE"))))
                .andExpect(status().isConflict());

        postJson("/api/v1/connections/requests/" + requestId + "/accept", Map.of(), aliceToken);

        // 5. Create direct conversation and send E2EE message (server stores ciphertext only)
        JsonNode convNode = postJson("/api/v1/conversations/direct", Map.of("targetUserId", bobId), aliceToken);
        String convId = convNode.at("/data/id").asText();
        String clientMsgId = UUID.randomUUID().toString();

        JsonNode msgNode = postJson("/api/v1/conversations/messages", Map.of(
                "clientMessageId", clientMsgId,
                "conversationId", convId,
                "type", "TEXT",
                "ciphertext", "base64:encrypted_payload_only_clients_can_read",
                "nonce", "base64:random_iv_12bytes",
                "algorithm", "AES-256-GCM"
        ), aliceToken);
        String msgId = msgNode.at("/data/id").asText();

        // Idempotent retry returns the same message ID
        JsonNode retryNode = postJson("/api/v1/conversations/messages", Map.of(
                "clientMessageId", clientMsgId,
                "conversationId", convId,
                "type", "TEXT",
                "ciphertext", "base64:encrypted_payload_only_clients_can_read",
                "nonce", "base64:random_iv_12bytes"
        ), aliceToken);
        assertThat(retryNode.at("/data/id").asText()).isEqualTo(msgId);

        // Bob marks message read & reacts
        postJson("/api/v1/conversations/messages/receipts", Map.of("messageId", msgId, "status", "READ"), bobToken);
        postJson("/api/v1/conversations/messages/" + msgId + "/reactions", Map.of("emoji", "👍"), bobToken);

        // 6. WebRTC ICE server config returns ephemeral TURN credentials
        JsonNode iceNode = getJson("/api/v1/calls/ice-servers", aliceToken);
        assertThat(iceNode.at("/data").size()).isGreaterThanOrEqualTo(2);
        assertThat(iceNode.at("/data/1/credential").asText()).isNotBlank();

        // Initiate voice call and reject
        JsonNode callNode = postJson("/api/v1/calls", Map.of(
                "calleeId", bobId,
                "callType", "VOICE",
                "conversationId", convId
        ), aliceToken);
        String callId = callNode.at("/data/id").asText();
        postJson("/api/v1/calls/signal", Map.of(
                "callId", callId,
                "targetUserId", aliceId,
                "signalType", "REJECT"
        ), bobToken);

        // 7. Refresh token rotation
        JsonNode refreshed = postJson("/api/v1/auth/refresh", Map.of("refreshToken", aliceRefresh), null);
        assertThat(refreshed.at("/data/accessToken").asText()).isNotBlank();

        // 8. Password recovery with one-time code (no email/phone)
        postJson("/api/v1/auth/recover", Map.of(
                "username", "alice_test",
                "recoveryCode", aliceRecovery,
                "newPassword", "RecoveredPass!789"
        ), null);
        postJson("/api/v1/auth/login", Map.of(
                "username", "alice_test",
                "password", "RecoveredPass!789"
        ), null);

        // 9. Admin dashboard: separate JWT, metadata-only overview, zero message contents
        mockMvc.perform(get("/api/v1/admin/overview").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isUnauthorized());

        JsonNode adminLogin = postJson("/api/v1/admin/auth/login", Map.of(
                "username", "testadmin",
                "password", "TestAdminPassword#2026"
        ), null);
        String adminToken = adminLogin.at("/data/accessToken").asText();

        JsonNode overview = getJson("/api/v1/admin/overview", adminToken);
        assertThat(overview.at("/data/totalUsers").asLong()).isGreaterThanOrEqualTo(2);
        assertThat(overview.at("/data/totalConnections").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(overview.at("/data/totalMessagesCount").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(overview.toString()).doesNotContain("encrypted_payload_only_clients_can_read");

        // Audit log recorded admin login
        JsonNode logs = getJson("/api/v1/admin/audit-logs", adminToken);
        assertThat(logs.at("/data/items/0/action").asText()).isEqualTo("ADMIN_LOGIN");
    }
}
