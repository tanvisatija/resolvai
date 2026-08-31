#!/usr/bin/env bash
# Seed data is applied automatically via Flyway V2__seed_data.sql when backend starts.
# This script verifies the backend is reachable after seeding.

set -euo pipefail
API="${API_URL:-http://localhost:8080/api/v1}"

echo "ResolveAI seed data is loaded via Flyway migration on backend startup."
echo "Verifying backend health..."
curl -sf "${API%/api/v1}/actuator/health" | grep -q UP && echo "Backend is healthy."
echo "Demo accounts:"
echo "  customer@resolveai.dev / Demo1234!"
echo "  engineer@resolveai.dev / Demo1234!"
echo "  manager@resolveai.dev / Demo1234!"
echo "  admin@resolveai.dev / Demo1234!"
