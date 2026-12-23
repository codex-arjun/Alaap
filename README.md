# Alaap — Private Identity-Based Real-Time Messaging

**Alaap** is a production-ready private messaging, voice, and video calling platform built with **zero email address or phone number required** for registration, recovery, or discovery.

## Architecture Overview

| Layer | Stack |
|---|---|
| **Mobile App** | React Native + TypeScript, React Navigation, Zustand, STOMP WebSocket, WebRTC (`react-native-webrtc`), Vision Camera QR Scanner, Keychain secure storage, Firebase Cloud Messaging |
| **Backend** | Java 21, Spring Boot 3.4 (modular monolith), Spring Security, JWT (separate user & admin secrets/issuers), Spring Data JPA, Flyway, Spring WebSocket, MinIO/S3, ZXing QR PNG, Swagger/OpenAPI |
| **Data & Infra** | PostgreSQL 16 (25 normalized tables, UUID PKs), Redis 7 (presence & rate limiting), MinIO (encrypted media blobs), coturn (STUN/TURN with ephemeral HMAC-SHA1 credentials), Nginx |
| **Admin Dashboard** | React 19 + TypeScript + Vite + Tailwind CSS + Recharts (metadata-only console; zero access to message bodies, passwords, keys, or calls) |

Full architecture, Mermaid ER diagram, module decomposition, and roadmap are documented in the project architecture specification.

---

## Key Privacy & Security Properties

- **Zero Email / Zero Phone**: Register with `fullName`, `age`, `gender`, `username`, and `password` (optional bio, country, language, avatar).
- **One-Time Recovery Codes**: Registration generates 8 human-readable recovery codes (displayed once, stored exclusively as BCrypt hashes) for password resets without email or SMS.
- **Privacy by Default**: `age` and `gender` default to `PRIVATE` visibility and are omitted from public profile lookups and QR scans.
- **Opaque QR & Connection Codes**: QR codes encode `alaap://connect?t=<256-bit-random-token>` — never passwords, PII, or JWTs. Users can rotate codes anytime.
- **End-to-End Encrypted Messaging**: Clients encrypt payloads before sending (`ciphertext`, `nonce`, `algorithm`, `senderKeyId`). Servers and administrators never see plaintext messages or media.
- **Separate Admin Auth & Audit Trail**: Admin tokens use a distinct JWT secret & issuer (`alaap-admin`). Every status change and report resolution is recorded in `admin_audit_logs`.
- **Real WebRTC Calling**: 1:1 voice and video calls use peer-to-peer WebRTC with STOMP signaling and time-limited coturn TURN credentials (`topology: P2P | SFU` ready for future group SFU integration).

---

## Quick Start with Docker Compose

1. Copy environment template and set strong random secrets:
   ```bash
   cp .env.example .env
   ```
   Edit `.env` and fill in `POSTGRES_PASSWORD`, `REDIS_PASSWORD`, `JWT_USER_SECRET`, `JWT_ADMIN_SECRET`, `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY`, `TURN_SHARED_SECRET`, and optionally `BOOTSTRAP_ADMIN_PASSWORD`.

2. Start all services:
   ```bash
   docker compose up -d --build
   ```

3. Endpoints:
   - **Backend REST API**: `http://localhost:8080/api/v1`
   - **Swagger / OpenAPI**: `http://localhost:8080/swagger-ui.html`
   - **WebSocket (STOMP)**: `ws://localhost:8080/ws`
   - **Admin Dashboard**: `http://localhost:3000`
   - **MinIO Console**: `http://localhost:9001`
   - **coturn (STUN/TURN)**: `localhost:3478`

---

## Local Development & Testing

### 1. Backend (`backend/`)
Requires Java 21 and Maven 3.9+.

```bash
cd backend
mvn test
```

The test suite runs against H2 in PostgreSQL compatibility mode (`application-test.yml`) and verifies:
- JWT separation between user and admin tokens
- Readable connection code & QR token entropy + unique recovery codes
- Zero-email/phone registration & one-time recovery code reset
- Privacy enforcement (`age` & `gender` hidden by default on QR/code lookup)
- Duplicate-proof connection request lifecycle & chat gating until connected
- E2EE message persistence, idempotent retry (`clientMessageId`), read receipts & reactions
- Ephemeral WebRTC TURN credentials & signaling
- Separate admin authentication, metadata-only overview (no message ciphertext leaked), and immutable audit logging

### 2. Admin Dashboard (`admin-dashboard/`)
```bash
cd admin-dashboard
npm install
npm run dev       # http://localhost:5173
npm run build     # production build
```

### 3. Mobile App (`mobile/`)
```bash
cd mobile
npm install
npm run typecheck
npx react-native run-android   # or run-ios
```
Configure `mobile/src/config/env.ts` with your backend URL (`10.0.2.2:8080` for Android emulator, `localhost:8080` for iOS simulator, or HTTPS domain in production). Add Firebase `google-services.json` (Android) / `GoogleService-Info.plist` (iOS) to enable background FCM push notifications.

---

## Core API Endpoints

| Area | Method & Path |
|---|---|
| **Auth** | `POST /api/v1/auth/register`, `/login`, `/refresh`, `/logout`, `/recover`, `/change-password`, `GET /sessions`, `DELETE /sessions/{id}` |
| **Profile & Identity** | `GET/PATCH/DELETE /api/v1/users/me`, `GET/PUT /me/privacy`, `GET /me/connection-code`, `POST /me/connection-code/rotate`, `GET /me/qr-code.png`, `POST /me/keys`, `GET /{id}/keys`, `POST /me/fcm-token` |
| **Connections** | `GET /api/v1/connections/lookup/{qr|code|username}`, `POST /requests`, `GET /requests/{incoming|outgoing}`, `POST /requests/{id}/{accept|reject}`, `DELETE /requests/{id}`, `GET /connections`, `DELETE /{userId}`, `POST/DELETE /block/{id}`, `GET /blocked`, `POST /reports` |
| **Messaging** | `GET /api/v1/conversations`, `POST /direct`, `POST /groups`, `GET /{id}/members`, `GET /{id}/messages`, `POST /messages`, `PATCH/DELETE /messages/{id}`, `POST /messages/{id}/reactions`, `POST /messages/receipts`, `PATCH /{id}/{mute|pin}`, `DELETE /{id}` |
| **Media** | `POST /api/v1/media/upload`, `GET /api/v1/media/{objectKey}` |
| **Calling (WebRTC)** | `GET /api/v1/calls/ice-servers`, `POST /api/v1/calls`, `POST /api/v1/calls/signal`, `GET /api/v1/calls/history`, STOMP `/app/call.signal` |
| **Notifications** | `GET /api/v1/notifications`, `GET /unread-count`, `POST /{id}/read`, `POST /read-all` |
| **Admin** | `POST /api/v1/admin/auth/login`, `GET /overview`, `GET /users`, `PATCH /users/{id}/status`, `GET /connections`, `/connections/pending`, `/connections/blocked`, `GET /reports`, `PATCH /reports/{id}`, `GET /analytics`, `GET /audit-logs` |
