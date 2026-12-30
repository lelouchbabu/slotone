#!/usr/bin/env bash
set -euo pipefail

# SlotOne MCP Server installer for Oracle Cloud Linux / Ubuntu (ARM64 or x86_64)
INSTALL_DIR="${SLOTONE_INSTALL_DIR:-$HOME/slotone-mcp}"
DATA_DIR="${SLOTONE_DATA_DIR:-$HOME/.slotone-mcp}"
PORT="${SLOTONE_MCP_PORT:-3847}"
HOST="${SLOTONE_MCP_HOST:-127.0.0.1}"

echo "==> Installing SlotOne MCP Server into $INSTALL_DIR"
mkdir -p "$DATA_DIR"

if ! command -v node >/dev/null 2>&1; then
  echo "ERROR: Node.js (>=20) is not installed on this server." >&2
  exit 1
fi

cd "$INSTALL_DIR"
npm ci --omit=dev 2>/dev/null || npm install
npm run build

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

# Install user-level systemd service (no root required)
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

[Install]
WantedBy=default.target
EOF

systemctl --user daemon-reload
systemctl --user enable --now slotone-mcp.service
loginctl enable-linger "$USER" 2>/dev/null || true

sleep 1
curl -fsS "http://127.0.0.1:${PORT}/health" && echo ""
echo "==> SlotOne MCP Server is LIVE!"
echo "    MCP Endpoint: http://127.0.0.1:${PORT}/mcp"
echo "    Env File:     $ENV_FILE"
