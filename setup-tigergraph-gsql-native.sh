#!/usr/bin/env bash
# Run this natively on a Linux machine (not on a Mac — the TigerGraph image is
# linux/amd64 only) from anywhere — it cd's into the right place itself.
# No sudo/root access assumed: Java 17 and Maven are reused from
# setup-ldbc-native.sh, or fetched as pinned tarballs under $HOME. Docker itself
# must already be usable without sudo — this script checks for that but can't
# set it up for you.
#
# Expects generate-all.sh to have already produced, for the chosen SF:
#   ldbc_snb_datagen_spark/out-sf${SF}/graphs/csv/bi/composite-projected-fk(-uncompressed)/
#   ldbc_snb_interactive_v2_impls/parameters-sf${SF}/
#   ldbc_snb_interactive_v2_impls/update-streams-sf${SF}/
set -eu

# ---- Adjust these two if your setup differs ----
REPO_ROOT="$HOME/IT3915/IT3915---Master-in-Informatics-Preparatory-Project"
SF=3
# -------------------------------------------------

LOCAL_OPT="$HOME/.local/opt"
mkdir -p "$LOCAL_OPT"

IMPLS_DIR="${REPO_ROOT}/ldbc_snb_interactive_v2_impls"
TIGERGRAPH_IMPL_DIR="${IMPLS_DIR}/tigergraph"

echo "==== 1. Confirm Docker is usable without sudo, and pull the TigerGraph image ===="
if ! docker info >/dev/null 2>&1; then
  echo "ERROR: 'docker info' failed. This script needs Docker usable without sudo"
  echo "(e.g. your user is in the 'docker' group, or rootless Docker is configured)."
  echo "Ask an admin to grant Docker access, then re-run this script."
  exit 1
fi

# vars.sh cd's into the tigergraph directory and defines TIGERGRAPH_IMAGE etc.
. "${TIGERGRAPH_IMPL_DIR}/scripts/vars.sh"
if ! docker pull ${TIGERGRAPH_DOCKER_PLATFORM_FLAG} "${TIGERGRAPH_IMAGE}"; then
  echo "ERROR: could not pull ${TIGERGRAPH_IMAGE}."
  echo "Check the available tags at https://hub.docker.com/r/tigergraph/community/tags"
  echo "and re-run with e.g. TIGERGRAPH_VERSION=<tag> $0"
  exit 1
fi

echo "==== 2. Java 17 (reuse setup-ldbc-native.sh's install if present, otherwise fetch it) ===="
# The TigerGraph connector targets Java 17 (java.net.http), so unlike Cypher
# both the build and the driver scripts run on Java 17.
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
cd "${TIGERGRAPH_IMPL_DIR}/driver"
cp "create-validation-parameters-sf${SF}.properties" create-validation-parameters.properties
cp "benchmark-sf${SF}.properties" benchmark.properties
echo "Copied SF${SF} property files over the base filenames."

cd "${TIGERGRAPH_IMPL_DIR}"

echo "==== 4. Build the Java driver-side TigerGraph query implementations ===="
scripts/build.sh
if [ ! -f target/tigergraph-2.0.0-SNAPSHOT.jar ]; then
  echo "ERROR: build finished but target/tigergraph-2.0.0-SNAPSHOT.jar is missing."
  exit 1
fi

echo "==== 5. Point at the generated (uncompressed) CSV dataset ===="
export LDBC_SNB_DATAGEN_DIR="${REPO_ROOT}/ldbc_snb_datagen_spark"
export SF=${SF}
. scripts/use-datagen-data-set.sh
echo "TIGERGRAPH_CSV_DIR resolved to: ${TIGERGRAPH_CSV_DIR}"

if [ ! -d "${TIGERGRAPH_CSV_DIR}" ]; then
  # Same steps as the TigerGraph section of scripts/generate-all.sh, so an
  # older generation run doesn't need all of Datagen re-run
  CYPHER_CSV_DIR="${LDBC_SNB_DATAGEN_DIR}/out-sf${SF}/graphs/csv/bi/composite-projected-fk"
  if [ ! -d "${CYPHER_CSV_DIR}" ]; then
    echo "ERROR: neither ${TIGERGRAPH_CSV_DIR} nor ${CYPHER_CSV_DIR} exists."
    echo "Run scripts/generate-all.sh first (see setup-ldbc-native-commands.txt)."
    exit 1
  fi
  echo "Uncompressed copy missing — creating it from ${CYPHER_CSV_DIR}"
  cp -r "${CYPHER_CSV_DIR}" "${TIGERGRAPH_CSV_DIR}"
  find "${TIGERGRAPH_CSV_DIR}" -type f -name "*.csv.gz" -exec gunzip {} +
  # Spark's checksum files no longer match the decompressed files
  find "${TIGERGRAPH_CSV_DIR}" -type f -name ".*.crc" -delete
fi

for dir in "${IMPLS_DIR}/parameters-sf${SF}" "${IMPLS_DIR}/update-streams-sf${SF}"; do
  if [ ! -d "${dir}" ] || [ -z "$(ls -A "${dir}")" ]; then
    echo "ERROR: ${dir} is missing or empty. Run scripts/generate-all.sh first."
    exit 1
  fi
done

echo "==== 6. Load the data (stops/deletes/recreates the container, creates schema, loads, installs queries) ===="
scripts/load-in-one-step.sh

echo "==== 7. Smoke check: vertex counts and one installed query over REST ===="
. scripts/vars.sh
TG_REST="http://localhost:14240/restpp"
TG_AUTH="tigergraph:tigergraph"   # must match user/password in driver/*.properties

echo "Vertex counts:"
curl --silent --show-error --fail -u "${TG_AUTH}" -X POST \
  "${TG_REST}/builtins/${TIGERGRAPH_GRAPH_NAME}" \
  -d '{"function":"stat_vertex_number","type":"*"}'
echo

# Second column of the Person CSV is the id
PERSON_FILE=$(find "${TIGERGRAPH_CSV_DIR}/initial_snapshot/dynamic/Person" -type f -name "*.csv" | head -1)
PERSON_ID=$(head -1 "${PERSON_FILE}" | cut -d'|' -f2 | tr -d '"')
echo "interactive_short_1 for Person ${PERSON_ID}:"
if ! curl --silent --show-error --fail -u "${TG_AUTH}" \
    "${TG_REST}/query/${TIGERGRAPH_GRAPH_NAME}/interactive_short_1?personId=${PERSON_ID}"; then
  echo
  echo "ERROR: the REST call failed. If it's HTTP 401/403, RESTPP rejects Basic auth"
  echo "for ${TG_AUTH} and the driver will fail the same way."
  exit 1
fi
echo

echo "==== 8. Back up the freshly loaded database (restored before every benchmark run) ===="
scripts/backup-database.sh

echo ""
echo "==== Done. TigerGraph should now be running at http://localhost:14240 (tigergraph/tigergraph) ===="
echo ""
echo "Next steps (copy one line at a time):"
echo "  cd ${TIGERGRAPH_IMPL_DIR}"
echo "  export JAVA_HOME=${LOCAL_OPT}/jdk17"
echo '  export PATH="$JAVA_HOME/bin:$PATH"'
echo ""
echo "Cross-validate against Neo4j (needs cypher/validation_params.json):"
echo "  cp ../cypher/validation_params.json ."
echo "  driver/validate.sh"
echo ""
echo "Or, without the Neo4j file (only checks that the queries run):"
echo "  driver/create-validation-parameters.sh"
echo ""
echo "Then run the benchmark:"
echo "  scripts/restore-database.sh"
echo "  driver/benchmark.sh"
echo ""
echo "Remember: validation and the benchmark mutate the database."
echo "Run scripts/restore-database.sh before every run."
