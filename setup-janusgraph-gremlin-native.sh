#!/usr/bin/env bash
# Run this natively on a Linux machine (not on a Mac, not inside the Ubuntu
# build container) from anywhere — it cd's into the right place itself.
# No sudo/root access assumed: Java 17 and Maven are reused from setup-ldbc-native.sh,
# or fetched as pinned tarballs under $HOME. Docker itself must already be usable
# without sudo (user in the 'docker' group, or rootless Docker) — this script checks
# for that but can't set it up for you.
#
# Expects generate-all.sh to have already produced, for the chosen SF:
#   ldbc_snb_datagen_spark/out-sf${SF}/graphs/csv/bi/composite-projected-fk/
#   ldbc_snb_interactive_v2_impls/parameters-sf${SF}/
#   ldbc_snb_interactive_v2_impls/update-streams-sf${SF}/
set -eu

# ---- Adjust these two if your setup differs ----
REPO_ROOT="$HOME/IT3915/IT3915---Master-in-Informatics-Preparatory-Project"
SF=10
# -------------------------------------------------

LOCAL_OPT="$HOME/.local/opt"
mkdir -p "$LOCAL_OPT"

IMPLS_DIR="${REPO_ROOT}/ldbc_snb_interactive_v2_impls"
JANUSGRAPH_IMPL_DIR="${IMPLS_DIR}/janusgraph"

echo "==== 1. Confirm Docker is usable without sudo ===="
if ! docker info >/dev/null 2>&1; then
  echo "ERROR: 'docker info' failed. This script needs Docker usable without sudo"
  echo "(e.g. your user is in the 'docker' group, or rootless Docker is configured)."
  echo "Ask an admin to grant Docker access, then re-run this script."
  exit 1
fi

echo "==== 2. Java 17 (reuse setup-ldbc-native.sh's install if present, otherwise fetch it) ===="
# The JanusGraph implementation is compiled for Java 17, so both the build and the driver scripts run on Java 17.
JDK17_VERSION=17.0.20.1+1
case "$(uname -m)" in
  x86_64) JDK_ARCH=x64 ;;
  aarch64) JDK_ARCH=aarch64 ;;
  *) echo "Unsupported architecture: $(uname -m)"; exit 1 ;;
esac

if [ -x "$LOCAL_OPT/jdk17/bin/java" ]; then
  echo "Using the Java 17 already installed at $LOCAL_OPT/jdk17"
else
  JDK17_TAG="jdk-${JDK17_VERSION/+/%2B}"
  JDK17_FILE="OpenJDK17U-jdk_${JDK_ARCH}_linux_hotspot_${JDK17_VERSION%+*}_${JDK17_VERSION#*+}.tar.gz"
  mkdir -p "$LOCAL_OPT/jdk17"
  curl -Ls "https://github.com/adoptium/temurin17-binaries/releases/download/${JDK17_TAG}/${JDK17_FILE}" \
    | tar xz -C "$LOCAL_OPT/jdk17" --strip-components=1
fi

export JAVA_HOME="$LOCAL_OPT/jdk17"
export PATH="$JAVA_HOME/bin:$PATH"
java -version

echo "==== 2b. Maven (reuse the install from setup-ldbc-native.sh if present, otherwise fetch it) ===="
MAVEN_VERSION=3.9.16
if command -v mvn >/dev/null 2>&1; then
  echo "Using the Maven already on PATH: $(command -v mvn)"
elif [ -x "$LOCAL_OPT/apache-maven-${MAVEN_VERSION}/bin/mvn" ]; then
  export PATH="$LOCAL_OPT/apache-maven-${MAVEN_VERSION}/bin:$PATH"
  echo "Using the Maven already installed at $LOCAL_OPT/apache-maven-${MAVEN_VERSION}"
else
  curl -Ls "https://dlcdn.apache.org/maven/maven-3/${MAVEN_VERSION}/binaries/apache-maven-${MAVEN_VERSION}-bin.tar.gz" \
    | tar xz -C "$LOCAL_OPT"
  export PATH="$LOCAL_OPT/apache-maven-${MAVEN_VERSION}/bin:$PATH"
fi
mvn -version | head -1

echo "==== 3. Use the SF${SF} property file variants as the active configs ===="
cd "${JANUSGRAPH_IMPL_DIR}/driver"
cp "create-validation-parameters-sf${SF}.properties" create-validation-parameters.properties
cp "benchmark-sf${SF}.properties" benchmark.properties
echo "Copied SF${SF} property files over the base filenames."

echo "==== 4. Build the LDBC driver and the Java driver-side JanusGraph implementation ===="
# The impls depend on the driver's SNAPSHOT artifact, so it has to be in the local Maven repository.
cd "${REPO_ROOT}/ldbc_snb_interactive_v2_driver"
mvn clean install -DskipTests
cd "${IMPLS_DIR}"
mvn clean package -DskipTests -Pjanusgraph
if [ ! -f "${JANUSGRAPH_IMPL_DIR}/target/janusgraph-2.0.0-SNAPSHOT.jar" ]; then
  echo "ERROR: build finished but janusgraph/target/janusgraph-2.0.0-SNAPSHOT.jar is missing."
  exit 1
fi

cd "${JANUSGRAPH_IMPL_DIR}"

echo "==== 5. Point at the generated CSV dataset ===="
export LDBC_SNB_DATAGEN_DIR="${REPO_ROOT}/ldbc_snb_datagen_spark"
export SF=${SF}
. scripts/use-datagen-data-set.sh
echo "JANUSGRAPH_CSV_DIR resolved to: ${JANUSGRAPH_CSV_DIR}"
if [ ! -d "${JANUSGRAPH_CSV_DIR}/initial_snapshot" ]; then
  echo "ERROR: ${JANUSGRAPH_CSV_DIR}/initial_snapshot doesn't exist. Did you run the CSV-format"
  echo "Datagen invocation from the cypher/README.md (--format csv --explode-edges"
  echo "--epoch-millis ...), e.g. via scripts/generate-all.sh?"
  exit 1
fi

for dir in "${IMPLS_DIR}/parameters-sf${SF}" "${IMPLS_DIR}/update-streams-sf${SF}"; do
  if [ ! -d "${dir}" ] || [ -z "$(ls -A "${dir}")" ]; then
    echo "ERROR: ${dir} is missing or empty. Run scripts/generate-all.sh first."
    exit 1
  fi
done

echo "==== 6. Load the data (deletes the database, starts the server, creates schema, loads offline, restarts) ===="
# Defaults in scripts/vars.sh are sized for SF0.1; override JANUSGRAPH_HEAP_SIZE /
# JANUSGRAPH_LOADER_HEAP_SIZE in the environment before running this script for larger SFs.
scripts/load-in-one-step.sh

echo "==== 7. Smoke check: look up one Person through the server (the path the driver uses) ===="
. scripts/vars.sh
# Second column of the Person CSV is the id
PERSON_FILE=$(find "${JANUSGRAPH_CSV_DIR}/initial_snapshot/dynamic/Person" -type f \( -name "*.csv" -o -name "*.csv.gz" \) | head -1)
PERSON_ID=$( (zcat -f "${PERSON_FILE}" || true) | head -1 | cut -d'|' -f2 | tr -d '"')
echo "g.V().has('Person', 'ldbcId', ${PERSON_ID}L).count()" > "${JANUSGRAPH_CONTAINER_ROOT}/smoke-check.groovy"
docker exec ${JANUSGRAPH_CONTAINER_NAME} mkdir -p ${JANUSGRAPH_DDL_MOUNT}
docker cp ddl/submit-script.groovy ${JANUSGRAPH_CONTAINER_NAME}:${JANUSGRAPH_DDL_MOUNT}/submit-script.groovy
docker cp "${JANUSGRAPH_CONTAINER_ROOT}/smoke-check.groovy" ${JANUSGRAPH_CONTAINER_NAME}:${JANUSGRAPH_DDL_MOUNT}/smoke-check.groovy
rm -f "${JANUSGRAPH_CONTAINER_ROOT}/smoke-check.groovy"
echo "Number of Person vertices with ldbcId ${PERSON_ID} (expected: 1):"
SMOKE_RESULT=$(docker exec --user janusgraph --workdir ${JANUSGRAPH_HOME} ${JANUSGRAPH_CONTAINER_NAME} \
  bin/gremlin.sh -e ${JANUSGRAPH_DDL_MOUNT}/submit-script.groovy ${JANUSGRAPH_DDL_MOUNT}/smoke-check.groovy)
echo "${SMOKE_RESULT}"
if ! echo "${SMOKE_RESULT}" | grep -qx 1; then
  echo "ERROR: the lookup did not find exactly one Person, so the load did not work as expected."
  exit 1
fi

echo "==== 8. Back up the freshly loaded database (restored before every benchmark run) ===="
scripts/backup-database.sh

echo ""
echo "==== Done. JanusGraph should now be running at ws://localhost:${JANUSGRAPH_PORT} ===="
echo ""
echo "Next steps (copy one line at a time):"
echo "  cd ${JANUSGRAPH_IMPL_DIR}"
echo "  export JAVA_HOME=${LOCAL_OPT}/jdk17"
echo '  export PATH="$JAVA_HOME/bin:$PATH"'
echo ""
echo "Cross-validate against Neo4j (needs cypher/validation_params.json):"
echo "  cp ../cypher/validation_params.json ."
echo "  driver/validate.sh"
echo ""
echo "Then run the benchmark:"
echo "  scripts/restore-database.sh"
echo "  driver/benchmark.sh"
echo ""
echo "Remember: validation and the benchmark mutate the database."
echo "Run scripts/restore-database.sh before every run."
