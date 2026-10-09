#!/usr/bin/env bash
# Run this natively on a Linux machine — no Docker container, and no sudo/root
# access assumed. Consolidates every fix discovered while getting SF-scale
# LDBC SNB Interactive v2 generation working for the Neo4j/Cypher implementation.
#
# Java 11, Java 17, Maven, and sbt are fetched as official tarballs and
# installed entirely under $HOME (no package manager, no sudo). Everything
# else (the apt packages from setup-ldbc-container.sh: python3, python3-pip,
# python3-venv, git, curl, unzip, build-essential, cmake, file — plus pandas)
# must already be present on the machine — this script only checks for them.
set -eu

# ---- Adjust if your checkout lives elsewhere ----
REPO_ROOT="$HOME/Documents/3.Semester/Fordypningsprosjekt"
# --------------------------------------------------

LOCAL_OPT="$HOME/.local/opt"
mkdir -p "$LOCAL_OPT"

echo "==== 1. Check required system tools (no sudo available — these must already be installed) ===="
# Mirrors the apt packages installed by setup-ldbc-container.sh. openjdk-11-jdk and openjdk-17-jdk
# are left out: this script installs those itself under $HOME (step 3). Maven is checked in step 4,
# which uses an installed Maven if there is one and otherwise installs it under $HOME.
missing=()

for entry in \
    python3:python3 \
    git:git \
    curl:curl \
    unzip:unzip \
    gcc:build-essential \
    g++:build-essential \
    make:build-essential \
    cmake:cmake \
    file:file \
    tar:tar; do
  cmd="${entry%%:*}"
  package="${entry#*:}"
  command -v "$cmd" >/dev/null 2>&1 || missing+=("$cmd (apt package: $package)")
done

if command -v gcc >/dev/null 2>&1; then
  echo 'int main(void) { return 0; }' | gcc -x c - -o /dev/null >/dev/null 2>&1 \
    || missing+=("working C compiler with libc headers (apt package: build-essential)")
fi

if command -v python3 >/dev/null 2>&1; then
  python3 -m pip --version >/dev/null 2>&1 || missing+=("pip for python3 (apt package: python3-pip)")
  # 'python3 -m venv --help' succeeds even when ensurepip is missing, so actually create a venv
  VENV_CHECK_DIR="$(mktemp -d)"
  python3 -m venv "$VENV_CHECK_DIR/venv" >/dev/null 2>&1 \
    || missing+=("venv for python3 (apt package: python3-venv)")
  rm -rf "$VENV_CHECK_DIR"
  python3 -c "import pandas" >/dev/null 2>&1 || missing+=("python3 pandas module (apt package: python3-pandas)")
fi

if [ "${#missing[@]}" -ne 0 ]; then
  echo "Missing required tools that this script cannot install without sudo:"
  printf '  - %s\n' "${missing[@]}"
  echo "Ask an admin to install these, then re-run this script."
  exit 1
fi
echo "All required base tools present."

echo "==== 2. sbt (official tarball, extracted under \$HOME — no sudo) ===="
curl -Ls https://github.com/sbt/sbt/releases/download/v1.9.9/sbt-1.9.9.tgz | tar xz -C "$LOCAL_OPT"
export PATH="$LOCAL_OPT/sbt/bin:$PATH"

echo "==== 3. Java 11 + Java 17 (pinned Eclipse Temurin tarballs, no sudo) ===="
JDK11_VERSION=11.0.32.1+1
JDK17_VERSION=17.0.20.1+1
case "$(uname -m)" in
  x86_64) JDK_ARCH=x64 ;;
  aarch64) JDK_ARCH=aarch64 ;;
  *) echo "Unsupported architecture: $(uname -m)"; exit 1 ;;
esac

jdk_url() {
  # $1 = feature version (11/17), $2 = full version with build (e.g. 11.0.32.1+1)
  local feature="$1" version="$2"
  local tag="jdk-${version/+/%2B}"
  local file="OpenJDK${feature}U-jdk_${JDK_ARCH}_linux_hotspot_${version%+*}_${version#*+}.tar.gz"
  echo "https://github.com/adoptium/temurin${feature}-binaries/releases/download/${tag}/${file}"
}

mkdir -p "$LOCAL_OPT/jdk11" "$LOCAL_OPT/jdk17"
curl -Ls "$(jdk_url 11 "$JDK11_VERSION")" | tar xz -C "$LOCAL_OPT/jdk11" --strip-components=1
curl -Ls "$(jdk_url 17 "$JDK17_VERSION")" | tar xz -C "$LOCAL_OPT/jdk17" --strip-components=1

export JAVA11_HOME="$LOCAL_OPT/jdk11"
export JAVA17_HOME="$LOCAL_OPT/jdk17"

echo "==== 4. Maven (use an installed one if present, otherwise official tarball, no sudo) ===="
MAVEN_VERSION=3.9.9
if command -v mvn >/dev/null 2>&1; then
  echo "Using the Maven already installed at $(command -v mvn)"
else
  echo "No Maven found — installing ${MAVEN_VERSION} under \$HOME"
  # archive.apache.org keeps every release; dlcdn.apache.org drops older versions once newer ones are out
  curl -fLs "https://archive.apache.org/dist/maven/maven-3/${MAVEN_VERSION}/binaries/apache-maven-${MAVEN_VERSION}-bin.tar.gz" \
    | tar xz -C "$LOCAL_OPT"
  export PATH="$LOCAL_OPT/apache-maven-${MAVEN_VERSION}/bin:$PATH"
fi

# Maven runs on Java, so check it with the JDK this script just installed
if ! JAVA_HOME="$JAVA17_HOME" mvn -version >/dev/null 2>&1; then
  echo "ERROR: Maven is not working ('mvn -version' failed). Check the download above, or install Maven"
  echo "(apt package: maven) and re-run this script."
  exit 1
fi
JAVA_HOME="$JAVA17_HOME" mvn -version | head -1

echo "==== 5. Java 11 as default for this session (Spark/Datagen needs 11, not 17) ===="
export JAVA_HOME="$JAVA11_HOME"
export PATH="$JAVA_HOME/bin:$PATH"
java -version

echo "==== 6. Build the driver (needs Java 17 — switched temporarily) ===="
cd "${REPO_ROOT}/ldbc_snb_interactive_v2_driver"
JAVA_HOME="$JAVA17_HOME" PATH="$JAVA17_HOME/bin:$PATH" \
  mvn clean package -DskipTests
cd "${REPO_ROOT}"

echo "==== 7. Python venv + pinned deps for Datagen tooling ===="
cd "${REPO_ROOT}/ldbc_snb_datagen_spark"
python3 -m venv .venv
source .venv/bin/activate
pip install -U pip
pip install networkit duckdb "pyspark==3.2.4"   # 3.2.4 matches Datagen's target Spark version — newer pyspark needs Java 17 and will break under Java 11
pip install ./tools
pip install pandas==1.5.3   # 1.5.3 is the last version to support Python 3.8 (Ubuntu 22.04 default)

echo "==== 8. Patch build.sbt: exclude dsol-xml transitive dep (TU Delft's Maven repo is broken/unreachable) ===="
if ! grep -q "excludeAll(ExclusionRule(organization = \"dsol\"))" build.sbt; then
  sed -i 's|"ca.umontreal.iro" %  "ssj" % "2.5",|"ca.umontreal.iro" %  "ssj" % "2.5" excludeAll(ExclusionRule(organization = "dsol")),|' build.sbt
fi
grep -n "ssj" build.sbt

echo "==== 9. Commit the build.sbt change (sbt-dynver appends a timestamp to dirty trees, breaking JAR filename lookups otherwise) ===="
git add build.sbt
git -c user.email="you@example.com" -c user.name="setup-script" commit -m "Exclude dsol-xml transitive dependency from ssj" || echo "(nothing to commit — already committed)"

echo "==== 10. Build the Datagen assembly JAR ===="
sbt assembly

export PLATFORM_VERSION=$(sbt -batch -error 'print platformVersion')
export DATAGEN_VERSION=$(sbt -batch -error 'print version')
export LDBC_SNB_DATAGEN_JAR=$(sbt -batch -error 'print assembly / assemblyOutputPath')
echo "JAR: $LDBC_SNB_DATAGEN_JAR"
ls -la "$LDBC_SNB_DATAGEN_JAR"

echo "==== Setup complete. Environment for this shell: ===="
cat << EOF

To generate data, run (adjust SF as needed):

  export SF=1
  export LDBC_SNB_DATAGEN_DIR=${REPO_ROOT}/ldbc_snb_datagen_spark
  export LDBC_SNB_DATAGEN_MAX_MEM=8G
  export LDBC_SNB_DRIVER_DIR=${REPO_ROOT}/ldbc_snb_interactive_v2_driver
  export DATA_INPUT_TYPE=parquet
  unset USE_DATAGEN_DOCKER
  export JAVA_HOME=$JAVA11_HOME
  export PATH="\$JAVA_HOME/bin:$LOCAL_OPT/sbt/bin:\$PATH"
  export LDBC_SNB_DATAGEN_JAR=$LDBC_SNB_DATAGEN_JAR

  cd ${REPO_ROOT}/ldbc_snb_interactive_v2_impls
  nohup bash scripts/generate-all.sh > ${REPO_ROOT}/generate.log 2>&1 &
  echo "Started as PID \$!"
  tail -f ${REPO_ROOT}/generate.log

KNOWN OPEN ISSUE (unresolved as of this script): the "people4Hops" factor table
has been failing to generate (no error, no output files) at SF1 and SF3 in prior
runs this session. Root cause not yet confirmed — leading theory is the 4-hop,
China-seeded sampling in FactorGenerationStage.scala silently produces zero rows
at these scale factors. If generate-all.sh fails again with:
  "No files found that match the pattern .../people4Hops/*.parquet"
this is a known unresolved issue, not a new problem — pick the investigation
back up from there rather than re-diagnosing from scratch.
EOF
