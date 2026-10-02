#!/usr/bin/env bash
# Run this ON YOUR MAC (not inside the Ubuntu container) from anywhere —
# it cd's into the right place itself. Requires real Docker access, which
# the Ubuntu container can't provide (no docker-in-docker).
set -eu

# ---- Adjust these two if your setup differs ----
REPO_ROOT="$HOME/Documents/3.Semester/Fordypningsprosjekt"
SF=3
# -------------------------------------------------

CYPHER_DIR="${REPO_ROOT}/ldbc_snb_interactive_v2_impls/cypher"
DRIVER_DIR="${REPO_ROOT}/ldbc_snb_interactive_v2_driver"

echo "==== 1. Select Java 17 for this session ===="
# NOTE: cypher/README.md says Java 8, but this is stale — the driver's own
# pom.xml pins maven-compiler-plugin to --release 17, so both the driver
# install and the cypher build need Java 17, not 8, as of this repo checkout.
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
export PATH="$JAVA_HOME/bin:$PATH"
java -version

echo "==== 2. Build AND INSTALL the driver into the local Maven repo (~/.m2) ===="
# 'install' (not just 'package') is required here — cypher's build resolves
# the driver as a Maven dependency from the local repo, so the JAR needs to
# actually be published there, compiled under the same Java version.
cd "${DRIVER_DIR}"
mvn clean install -DskipTests

echo "==== 3. Use the SF${SF} property file variants as the active configs ===="
cd "${CYPHER_DIR}/driver"

cp "create-validation-parameters-sf${SF}.properties" create-validation-parameters.properties

# Not every scale factor has a pre-made benchmark-sf<N>.properties (as of
# writing, only benchmark-sf1.properties ships in the repo). If the SF-specific
# file doesn't exist, derive it from the SF1 template by rewriting the
# scale-factor-dependent lines rather than failing outright.
if [ -f "benchmark-sf${SF}.properties" ]; then
  cp "benchmark-sf${SF}.properties" benchmark.properties
  echo "Copied benchmark-sf${SF}.properties directly."
else
  echo "No benchmark-sf${SF}.properties found — deriving one from benchmark-sf1.properties."
  sed \
    -e "s|update-streams-sf1/|update-streams-sf${SF}/|" \
    -e "s|parameters-sf1/|parameters-sf${SF}/|" \
    -e "s|ldbc.snb.interactive.scale_factor=1|ldbc.snb.interactive.scale_factor=${SF}|" \
    benchmark-sf1.properties > benchmark.properties
  echo "Derived benchmark.properties for SF${SF}:"
  grep -n "updates_dir\|parameters_dir\|scale_factor" benchmark.properties
  echo "^ Double-check these lines are correct before running the benchmark."
fi

echo "==== 3b. Guard: verify the ACTIVE property files actually match SF=${SF} ===="
# Catches stale leftovers from a previous run at a different SF (this bit us
# once already — properties silently still pointing at e.g. parameters-sf10/
# after switching back to SF3).
for f in create-validation-parameters.properties benchmark.properties; do
  if grep -qE "parameters-sf[0-9.]+/" "$f"; then
    ACTUAL_SF=$(grep -oE "parameters-sf[0-9.]+/" "$f" | head -1 | sed -E 's/parameters-sf([0-9.]+)\//\1/')
    if [ "$ACTUAL_SF" != "${SF}" ]; then
      echo "ERROR: $f references parameters-sf${ACTUAL_SF}/, but SF is set to ${SF}."
      echo "This file is stale — re-run this script (which regenerates it above) rather than editing by hand,"
      echo "or double-check the SF variable at the top of this script."
      exit 1
    fi
  fi
  if ! grep -qE "scale_factor=${SF}([^0-9.]|$)" "$f"; then
    echo "ERROR: $f's scale_factor line does not match SF=${SF}. Found:"
    grep -n "scale_factor" "$f"
    exit 1
  fi
done
echo "OK: both property files consistently reference SF=${SF}."

echo "==== 3c. Guard: verify the actual SF${SF} parameter/update-stream data exists on disk ===="
PARAMS_DIR="${REPO_ROOT}/ldbc_snb_interactive_v2_impls/parameters-sf${SF}"
UPDATES_DIR="${REPO_ROOT}/ldbc_snb_interactive_v2_impls/update-streams-sf${SF}"
if [ ! -f "${PARAMS_DIR}/interactive-3b.parquet" ]; then
  echo "ERROR: ${PARAMS_DIR}/interactive-3b.parquet not found."
  echo "Data for SF=${SF} hasn't been generated (or generation failed) — run"
  echo "the generate-all.sh retry loop for SF=${SF} before continuing."
  exit 1
fi
if [ ! -d "${UPDATES_DIR}" ] || [ -z "$(ls -A "${UPDATES_DIR}" 2>/dev/null)" ]; then
  echo "ERROR: ${UPDATES_DIR} is missing or empty."
  exit 1
fi
echo "OK: found parameter and update-stream data for SF=${SF} on disk."

cd "${CYPHER_DIR}"

echo "==== 4. Install Python driver dependencies ===="
scripts/install-dependencies.sh

echo "==== 5. Build the Java driver-side Cypher query implementations (Java 17) ===="
scripts/build.sh

echo "==== 6. Point at the generated CSV dataset ===="
export LDBC_SNB_DATAGEN_DIR="${REPO_ROOT}/ldbc_snb_datagen_spark"
export SF=${SF}
. scripts/use-datagen-data-set.sh
echo "NEO4J_CSV_DIR resolved to: ${NEO4J_CSV_DIR}"
if [ ! -d "${NEO4J_CSV_DIR}" ]; then
  echo "ERROR: that directory doesn't exist. Did you run the CSV-format Datagen"
  echo "invocation from the cypher/README.md (--format csv --explode-edges"
  echo "--epoch-millis ...), not just the earlier parquet/BI generation?"
  exit 1
fi

echo "==== 7. Override NEO4J_AUTH so it matches the properties files (user=neo4j, password=admin) ===="
# start.sh hardcodes --env NEO4J_AUTH=none *before* appending \${NEO4J_ENV_VARS},
# so this override wins on the final docker run command line.
export NEO4J_ENV_VARS='--env NEO4J_AUTH=neo4j/admin'

echo "==== 8. Load the data (stops/deletes/recreates the container, imports, starts, builds indices) ===="
scripts/load-in-one-step.sh

echo ""
echo "==== Done. Neo4j should now be running at bolt://localhost:7687 (neo4j/admin) ===="
echo ""
echo "Next steps (still in ${CYPHER_DIR}, with JAVA_HOME still set to Java 17):"
echo "  driver/create-validation-parameters.sh"
echo "  driver/validate.sh"
echo "  driver/benchmark.sh"
echo ""
echo "Remember: benchmark.sh mutates the database. Before each subsequent run:"
echo "  scripts/backup-database.sh     # once, right after this load"
echo "  scripts/restore-database.sh    # before every run after the first"
