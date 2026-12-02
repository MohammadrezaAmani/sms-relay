#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
kotlinc app/src/main/java/dev/messagerelay/TransactionFilter.kt scripts/FilterSmoke.kt -include-runtime -d "$tmp/filter.jar"
java -jar "$tmp/filter.jar"
