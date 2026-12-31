#!/usr/bin/env bash
set -euo pipefail

# SlotOne MCP Server installer & updater for Oracle Cloud Linux / Ubuntu (ARM64 or x86_64)
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
INSTALL_DIR="${SLOTONE_INSTALL_DIR:-$SCRIPT_DIR}"
DATA_DIR="${SLOTONE_DATA_DIR:-$HOME/.slotone-mcp}"
PORT="${SLOTONE_MCP_PORT:-3847}"
HOST="${SLOTONE_MCP_HOST:-127.0.0.1}"

echo "==> Deploying SlotOne MCP Server from $INSTALL_DIR"
mkdir -p "$DATA_DIR"
chmod 700 "$DATA_DIR"

if ! command -v node >/dev/null 2>&1; then
  echo "ERROR: Node.js (>=20) is not installed on this server." >&2
  exit 1
fi

cd "$INSTALL_DIR"
# Install full dependencies (devDependencies include typescript for tsc build)
if [ -f package-lock.json ]; then
  npm ci
else
  npm install
fi
npm run build
npm test

ENV_FILE="$DATA_DIR/slotone-mcp.env"
if [ ! -f "$ENV_FILE" ]; then
  TOKEN="$(openssl rand -hex 24 2>/dev/null || node -e 'console.log(require("crypto").randomBytes(24).toString("hex"))')"
  cat > "$ENV_FILE" <<EOF
SLOTONE_DATA_DIR=$DATA_DIR
SLOTONE_MCP_HOST=$HOST
SLOTONE_MCP_PORT=$PORT
SLOTONE_MCP_TOKEN=$TOKEN
EOF
  chmod 600 "$ENV_FILE"
  echo "==> Generated new Bearer token in $ENV_FILE"
fi

# Install or refresh user-level systemd service (no root required)
SYSTEMD_USER_DIR="$HOME/.config/systemd/user"
mkdir -p "$SYSTEMD_USER_DIR"
NODE_BIN="$(command -v node)"

cat > "$SYSTEMD_USER_DIR/slotone-mcp.service" <<EOF
[Unit]
Description=SlotOne MCP Server for OpenBot
After=network-online.target

[Service]
Type=simple
WorkingDirectory=$INSTALL_DIR
EnvironmentFile=$ENV_FILE
ExecStart=$NODE_BIN $INSTALL_DIR/dist/src/index.js
Restart=always
RestartSec=3
KillSignal=SIGTERM
TimeoutStopSec=10

[Install]
WantedBy=default.target
EOF

systemctl --user daemon-reload
systemctl --user enable slotone-mcp.service
systemctl --user restart slotone-mcp.service
loginctl enable-linger "$USER" 2>/dev/null || true

# Wait for /health up to 10s
for _ in $(seq 1 20); do
  if curl -fsS "http://127.0.0.1:${PORT}/health" >/dev/null 2>&1; then
    break
  fi
  sleep 0.5
done

curl -fsS "http://127.0.0.1:${PORT}/health" && echo ""
echo "==> SlotOne MCP Server is LIVE!"
echo "    MCP Endpoint: http://127.0.0.1:${PORT}/mcp"
echo "    Env File:     $ENV_FILE"
