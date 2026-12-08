#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${1:-http://localhost:8080}"

echo "[PayPulse] Checking service health at ${BASE_URL}/actuator/health..."
curl -fsS "${BASE_URL}/actuator/health"
echo ""

echo "[PayPulse] Checking third-party FX quote endpoint..."
curl -fsS "${BASE_URL}/api/fx/rate?from=USD&to=INR"
echo ""

echo "[PayPulse] All smoke checks passed."
