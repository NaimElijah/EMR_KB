#!/usr/bin/env bash
# Starts a cluster with the jar that was just built. Run it through: docker compose run --rm launch ...
set -euo pipefail

exec java -Dlog4j.configuration=file:scripts/log4j.properties \
  -cp "target/classes:$(cat target/classpath.txt)" \
  dsp.knowledgebase.cloud.ClusterLauncher "$@"
