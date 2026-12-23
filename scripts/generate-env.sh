#!/usr/bin/env bash
set -euo pipefail

OUT="${1:-.env}"
if [[ -f "$OUT" && "${FORCE:-0}" != "1" ]]; then
  echo "$OUT already exists. Run with FORCE=1 to overwrite." >&2
  exit 1
fi

rand() { openssl rand -base64 "$1" | tr '+/' '-_' | tr -d '=\n'; }

PG_PASS="$(rand 24)"
REDIS_PASS="$(rand 24)"
JWT_USER="$(rand 48)"
JWT_ADMIN="$(rand 48)"
ADMIN_PASS="$(rand 18)"
MINIO_KEY="alaap-$(rand 8)"
MINIO_SECRET="$(rand 28)"
TURN_SECRET="$(rand 32)"

cat > "$OUT" <<EOF
POSTGRES_DB=alaap
POSTGRES_USER=alaap_user
POSTGRES_PASSWORD=$PG_PASS
POSTGRES_PORT=5432

REDIS_HOST=redis
REDIS_PORT=6379
REDIS_PASSWORD=$REDIS_PASS

JWT_USER_SECRET=$JWT_USER
JWT_ADMIN_SECRET=$JWT_ADMIN
JWT_ACCESS_TTL_SECONDS=900
JWT_REFRESH_TTL_SECONDS=2592000

BOOTSTRAP_ADMIN_USERNAME=superadmin
BOOTSTRAP_ADMIN_FULL_NAME=Alaap Super Administrator
BOOTSTRAP_ADMIN_PASSWORD=$ADMIN_PASS

STORAGE_ENDPOINT=http://minio:9000
STORAGE_PUBLIC_URL=http://localhost:9000
STORAGE_ACCESS_KEY=$MINIO_KEY
STORAGE_SECRET_KEY=$MINIO_SECRET
STORAGE_BUCKET=alaap-media
STORAGE_REGION=us-east-1

STUN_URLS=stun:stun.l.google.com:19302,stun:localhost:3478
TURN_URLS=turn:localhost:3478?transport=udp,turn:localhost:3478?transport=tcp
TURN_SHARED_SECRET=$TURN_SECRET
TURN_REALM=alaap.local
TURN_CREDENTIAL_TTL_SECONDS=3600

FCM_ENABLED=false
FCM_CREDENTIALS_PATH=

CORS_ALLOWED_ORIGINS=http://localhost:5173,http://localhost:3000,http://localhost:8081
SERVER_PORT=8080
SPRING_PROFILES_ACTIVE=prod
VITE_API_BASE_URL=http://localhost:8080/api/v1
EOF

chmod 600 "$OUT"
echo "Generated $OUT (mode 600). Bootstrap admin username: superadmin"
echo "Bootstrap admin password: $ADMIN_PASS"
