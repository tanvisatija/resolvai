#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [ ! -f .env ]; then
  cp .env.example .env
  echo "Created .env from .env.example"
fi

echo "Installing dependencies..."
(cd notification-service && npm ci)
(cd dashboard && npm ci)

if [ -f backend/mvnw ]; then
  (cd backend && ./mvnw -q -DskipTests package)
elif command -v mvn >/dev/null 2>&1; then
  (cd backend && mvn -q -DskipTests package)
else
  echo "Warning: Maven not found. Install Maven or add mvnw wrapper."
fi

echo "Setup complete. Run 'make dev' or 'docker compose up --build' to start."
