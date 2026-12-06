#!/usr/bin/env bash
set -euo pipefail

COUNT="${1:-100000}"
CHUNK_SIZE="${2:-2000}"
SEED="${3:-42}"
NAMESPACE="${4:-BENCH-RUN-1}"
RESET_NAMESPACE="${5:-true}"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
JAR_PATH="$PROJECT_ROOT/target/voxguard-1.0.0.jar"

if [ ! -f "$JAR_PATH" ]; then
  echo "Packaged JAR not found at $JAR_PATH. Building with Maven..."
  (cd "$PROJECT_ROOT" && mvn -DskipTests package)
fi

echo "Running VoxGuard ${COUNT}-call end-to-end benchmark (namespace=${NAMESPACE}, seed=${SEED})..."
java -Xmx1024m -jar "$JAR_PATH" \
  --spring.main.web-application-type=none \
  --spring.datasource.url="jdbc:h2:file:${PROJECT_ROOT}/data/voxguard-benchmark;DB_CLOSE_ON_EXIT=TRUE" \
  --voxguard.benchmark.run=true \
  --voxguard.benchmark.count="$COUNT" \
  --voxguard.benchmark.chunk-size="$CHUNK_SIZE" \
  --voxguard.benchmark.seed="$SEED" \
  --voxguard.benchmark.namespace="$NAMESPACE" \
  --voxguard.benchmark.reset-namespace="$RESET_NAMESPACE" \
  --voxguard.benchmark.output-file="${PROJECT_ROOT}/data/benchmark-latest.json"
