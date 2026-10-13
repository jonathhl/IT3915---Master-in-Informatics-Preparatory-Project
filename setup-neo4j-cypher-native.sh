#!/usr/bin/env bash
# Run this natively on a Linux machine (not on a Mac, not inside the Ubuntu
# build container) from anywhere — it cd's into the right place itself.
# No sudo/root access assumed: Java 8 is fetched as a pinned official tarball
# and installed under $HOME. Docker itself must already be usable without
# sudo (user in the 'docker' group, or rootless Docker) — this script checks
# for that but can't set it up for you.
set -eu

# ---- Adjust these two if your setup differs ----
REPO_ROOT="$HOME/IT3915/IT3915---Master-in-Informatics-Preparatory-Project"
SF=0.1
# -------------------------------------------------

LOCAL_OPT="$HOME/.local/opt"
mkdir -p "$LOCAL_OPT"

CYPHER_DIR="${REPO_ROOT}/ldbc_snb_interactive_v2_impls/cypher"

echo "==== 1. Confirm Docker is usable without sudo ===="
if ! docker info >/dev/null 2>&1; then
  echo "ERROR: 'docker info' failed. This script needs Docker usable without sudo"
  echo "(e.g. your user is in the 'docker' group, or rootless Docker is configured)."
  echo "Ask an admin to grant Docker access, then re-run this script."
  exit 1
fi

echo "==== 2. Java 8 (pinned Eclipse Temurin tarball, no sudo) ===="
JDK8_VERSION=8u504-b01
case "$(uname -m)" in
  x86_64) JDK_ARCH=x64 ;;
  aarch64) JDK_ARCH=aarch64 ;;
  *) echo "Unsupported architecture: $(uname -m)"; exit 1 ;;
esac

JDK8_FILEVER="${JDK8_VERSION//-/}"
JDK8_URL="https://github.com/adoptium/temurin8-binaries/releases/download/jdk${JDK8_VERSION}/OpenJDK8U-jdk_${JDK_ARCH}_linux_hotspot_${JDK8_FILEVER}.tar.gz"

mkdir -p "$LOCAL_OPT/jdk8"
curl -Ls "$JDK8_URL" | tar xz -C "$LOCAL_OPT/jdk8" --strip-components=1

export JAVA_HOME="$LOCAL_OPT/jdk8"
export PATH="$JAVA_HOME/bin:$PATH"
java -version

echo "==== 2b. Java 17 (reuse setup-ldbc-native.sh's install if present, otherwise fetch it) ===="
JDK17_VERSION=17.0.20.1+1
if [ -x "$LOCAL_OPT/jdk17/bin/java" ]; then
  echo "Using the Java 17 already installed at $LOCAL_OPT/jdk17"
else
  JDK17_TAG="jdk-${JDK17_VERSION/+/%2B}"
  JDK17_FILE="OpenJDK17U-jdk_${JDK_ARCH}_linux_hotspot_${JDK17_VERSION%+*}_${JDK17_VERSION#*+}.tar.gz"
  mkdir -p "$LOCAL_OPT/jdk17"
  curl -Ls "https://github.com/adoptium/temurin17-binaries/releases/download/${JDK17_TAG}/${JDK17_FILE}" \
    | tar xz -C "$LOCAL_OPT/jdk17" --strip-components=1
fi
JAVA17_HOME="$LOCAL_OPT/jdk17"

echo "==== 2c. Maven (reuse the install from setup-ldbc-native.sh if present, otherwise fetch it) ===="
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
cd "${CYPHER_DIR}/driver"
cp "create-validation-parameters-sf${SF}.properties" create-validation-parameters.properties
cp "benchmark-sf${SF}.properties" benchmark.properties
echo "Copied SF${SF} property files over the base filenames."

cd "${CYPHER_DIR}"

echo "==== 4. Install Python driver dependencies ===="
scripts/install-dependencies.sh

echo "==== 5. Build the Java driver-side Cypher query implementations ===="
# Built with Java 17 (javac can read the driver's Java-17-targeted dependency
# jar) but still produces Java-8-target bytecode, per the impls parent pom.
JAVA_HOME="$JAVA17_HOME" PATH="$JAVA17_HOME/bin:$PATH" scripts/build.sh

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
echo "Next steps (still in ${CYPHER_DIR}, with JAVA_HOME still set to Java 8):"
echo "  driver/create-validation-parameters.sh"
echo "  driver/validate.sh"
echo "  driver/benchmark.sh"
echo ""
echo "Remember: benchmark.sh mutates the database. Before each subsequent run:"
echo "  scripts/backup-database.sh     # once, right after this load"
echo "  scripts/restore-database.sh    # before every run after the first"
