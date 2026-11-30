#!/usr/bin/env bash
# Runs the firestore.rules tests (firestore-tests/) against the Firestore emulator. Needs Node and Java.
# Usage: scripts/rules-test.sh
set -euo pipefail
cd "$(dirname "$0")/../firestore-tests"
[ -d node_modules ] || npm ci --no-audit --no-fund --ignore-scripts
npm run --silent emulator:test
