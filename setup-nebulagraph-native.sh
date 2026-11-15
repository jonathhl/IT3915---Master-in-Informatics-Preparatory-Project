#!/usr/bin/env bash
# Run this natively on a Linux machine from anywhere — it cd's into the right place itself.
# No sudo/root access assumed: Java 17 and Maven are reused from setup-ldbc-native.sh,
# or fetched as pinned tarballs under $HOME. Docker (with the compose plugin) must already
# be usable without sudo — this script checks for that but can't set it up for you.
# The NebulaGraph cluster (metad, storaged, graphd) runs from nebulagraph/docker-compose.yaml;
# the console and Importer run as temporary containers on the same network.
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
NEBULA_IMPL_DIR="${IMPLS_DIR}/nebulagraph"

echo "==== 1. Confirm Docker (and docker compose) is usable without sudo, and pull the NebulaGraph images ===="
if ! docker info >/dev/null 2>&1; then
  echo "ERROR: 'docker info' failed. This script needs Docker usable without sudo"
  echo "(e.g. your user is in the 'docker' group, or rootless Docker is configured)."
  echo "Ask an admin to grant Docker access, then re-run this script."
  exit 1
fi
if ! docker compose version >/dev/null 2>&1; then
  echo "ERROR: 'docker compose' is not available. scripts/start.sh needs the Docker Compose v2 plugin."
  exit 1
fi
if ! command -v python3 >/dev/null 2>&1; then
  echo "ERROR: python3 not found. scripts/load-data.sh needs it to encode the CSV files (standard library only)."
  exit 1
fi

# vars.sh cd's into the nebulagraph directory and defines NEBULA_VERSION and the image names
. "${NEBULA_IMPL_DIR}/scripts/vars.sh"
for image in \
    "vesoft/nebula-metad:${NEBULA_VERSION}" \
    "vesoft/nebula-storaged:${NEBULA_VERSION}" \
    "vesoft/nebula-graphd:${NEBULA_VERSION}" \
    "${NEBULA_CONSOLE_IMAGE}" \
    "${NEBULA_IMPORTER_IMAGE}"; do
  if ! docker pull --quiet "${image}"; then
    echo "ERROR: could not pull ${image}."
    echo "Check the available tags at https://hub.docker.com/u/vesoft"
    echo "and re-run with e.g. NEBULA_VERSION=<tag> $0"
    exit 1
  fi
done

echo "==== 2. Java 17 (reuse setup-ldbc-native.sh's install if present, otherwise fetch it) ===="
# The NebulaGraph connector is compiled with release 17 (nebulagraph/pom.xml), so both the build and the driver scripts run on Java 17.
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
cd "${NEBULA_IMPL_DIR}/driver"
cp "create-validation-parameters-sf${SF}.properties" create-validation-parameters.properties
cp "benchmark-sf${SF}.properties" benchmark.properties
echo "Copied SF${SF} property files over the base filenames."

echo "==== 4. Build the Java driver-side NebulaGraph connector ===="
# nebulagraph has no scripts/build.sh; this is what the other implementations' build.sh run, with the nebulagraph profile
cd "${IMPLS_DIR}"
mvn clean package -DskipTests -Pnebulagraph
cd "${NEBULA_IMPL_DIR}"
if [ ! -f target/nebulagraph-2.0.0-SNAPSHOT.jar ]; then
  echo "ERROR: build finished but target/nebulagraph-2.0.0-SNAPSHOT.jar is missing."
  exit 1
fi

echo "==== 5. Point at the generated CSV dataset ===="
# encode-csv.py reads both .csv and .csv.gz, so the compressed Cypher data set is used directly (no uncompressed copy needed)
export LDBC_SNB_DATAGEN_DIR="${REPO_ROOT}/ldbc_snb_datagen_spark"
export SF=${SF}
. scripts/use-datagen-data-set.sh
echo "NEBULA_CSV_DIR resolved to: ${NEBULA_CSV_DIR}"

if [ ! -d "${NEBULA_CSV_DIR}/initial_snapshot" ]; then
  echo "ERROR: ${NEBULA_CSV_DIR}/initial_snapshot does not exist."
  echo "Run scripts/generate-all.sh first (see setup-ldbc-native-commands.txt)."
  exit 1
fi

for dir in "${IMPLS_DIR}/parameters-sf${SF}" "${IMPLS_DIR}/update-streams-sf${SF}"; do
  if [ ! -d "${dir}" ] || [ -z "$(ls -A "${dir}")" ]; then
    echo "ERROR: ${dir} is missing or empty. Run scripts/generate-all.sh first."
    exit 1
  fi
done

echo "==== 6. Load the data (removes containers and data, starts the cluster, creates schema, encodes, imports, checks counts) ===="
scripts/load-in-one-step.sh

echo "==== 7. Smoke check: vertex/edge counts and one query through graphd ===="
. scripts/vars.sh

echo "Vertex and edge counts (SHOW STATS):"
scripts/stats.sh

# Second column of the Person CSV is the id; VID = (Person type code 1 << 56) | id, as in encode-csv.py
PERSON_FILE=$(find "${NEBULA_CSV_DIR}/initial_snapshot/dynamic/Person" -type f \( -name "part-*.csv" -o -name "part-*.csv.gz" \) | head -1)
case "${PERSON_FILE}" in
  *.gz) PERSON_ID=$(gzip -dc "${PERSON_FILE}" | head -1 | cut -d'|' -f2 | tr -d '"') ;;
  *)    PERSON_ID=$(head -1 "${PERSON_FILE}" | cut -d'|' -f2 | tr -d '"') ;;
esac
PERSON_VID=$(( (1 << 56) | PERSON_ID ))

echo "interactive-short-1 for Person ${PERSON_ID} (VID ${PERSON_VID}):"
SMOKE_OUTPUT=$(scripts/console.sh -e "USE ${NEBULA_SPACE}; MATCH (n:Person)-[:IS_LOCATED_IN]->(p:City) WHERE id(n) == ${PERSON_VID} RETURN n.Person.firstName AS firstName, n.Person.lastName AS lastName, p.Place.id AS cityId" 2>&1) || true
echo "${SMOKE_OUTPUT}"
if echo "${SMOKE_OUTPUT}" | grep -q '\[ERROR' || ! echo "${SMOKE_OUTPUT}" | grep -q 'Got 1 rows'; then
  echo "ERROR: the query did not return exactly one row, so the driver will likely fail too."
  exit 1
fi

if ! (exec 3<>"/dev/tcp/127.0.0.1/${NEBULA_PORT}") 2>/dev/null; then
  echo "ERROR: graphd is not reachable from the host on 127.0.0.1:${NEBULA_PORT}, which is where the driver connects."
  exit 1
fi
echo "graphd is reachable from the host on 127.0.0.1:${NEBULA_PORT}."

echo "==== 8. Back up the freshly loaded database (restored before every benchmark run) ===="
scripts/backup-database.sh

echo ""
echo "==== Done. NebulaGraph graphd should now be running at localhost:${NEBULA_PORT} (${NEBULA_USER}/${NEBULA_PASSWORD}, space ${NEBULA_SPACE}) ===="
echo ""
echo "Next steps (copy one line at a time):"
echo "  cd ${NEBULA_IMPL_DIR}"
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
