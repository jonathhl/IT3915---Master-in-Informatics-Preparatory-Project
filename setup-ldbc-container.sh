#!/usr/bin/env bash
# Run this INSIDE the fresh Ubuntu container, from /work.
# Consolidates every fix discovered while getting SF-scale LDBC SNB Interactive v2
# generation working for the Neo4j/Cypher implementation.
set -eu

echo "==== 1. System packages ===="
apt update && apt install -y \
  python3 python3-pip python3-venv git curl unzip build-essential cmake \
  openjdk-11-jdk openjdk-17-jdk maven file

echo "==== 2. sbt (official tarball, not apt) ===="
curl -Ls https://github.com/sbt/sbt/releases/download/v1.9.9/sbt-1.9.9.tgz | tar xz -C /usr/local
export PATH="/usr/local/sbt/bin:$PATH"

echo "==== 3. Java 11 as default for this session (Spark/Datagen needs 11, not 17) ===="
export JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64
export PATH="$JAVA_HOME/bin:$PATH"
java -version

echo "==== 4. Build the driver (needs Java 17 — switched temporarily) ===="
cd /work/ldbc_snb_interactive_v2_driver
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 PATH="/usr/lib/jvm/java-17-openjdk-amd64/bin:$PATH" \
  mvn clean package -DskipTests
cd /work

echo "==== 5. Python venv + pinned deps for Datagen tooling ===="
cd /work/ldbc_snb_datagen_spark
python3 -m venv .venv
source .venv/bin/activate
pip install -U pip
# Installed together in one resolve so numpy/pandas land as a matched ABI pair
# (installing pandas separately after other deps pull in a different numpy
# causes "numpy.dtype size changed, may indicate binary incompatibility").
# 3.2.4 pyspark matches Datagen's target Spark version — newer pyspark needs
# Java 17 and will break under Java 11.
pip install --no-cache-dir numpy pandas networkit duckdb "pyspark==3.2.4"
pip install ./tools
python3 -c "import numpy, pandas, duckdb, networkit; print('deps OK:', numpy.__version__, pandas.__version__)"

echo "==== 6. Patch build.sbt: exclude dsol-xml transitive dep (TU Delft's Maven repo is broken/unreachable) ===="
if ! grep -q "excludeAll(ExclusionRule(organization = \"dsol\"))" build.sbt; then
  sed -i 's|"ca.umontreal.iro" %  "ssj" % "2.5",|"ca.umontreal.iro" %  "ssj" % "2.5" excludeAll(ExclusionRule(organization = "dsol")),|' build.sbt
fi
grep -n "ssj" build.sbt

echo "==== 7. Commit the build.sbt change (sbt-dynver appends a timestamp to dirty trees, breaking JAR filename lookups otherwise) ===="
git add build.sbt
git -c user.email="you@example.com" -c user.name="setup-script" commit -m "Exclude dsol-xml transitive dependency from ssj" || echo "(nothing to commit — already committed)"

echo "==== 8. Build the Datagen assembly JAR ===="
sbt assembly

export PLATFORM_VERSION=$(sbt -batch -error 'print platformVersion')
export DATAGEN_VERSION=$(sbt -batch -error 'print version')
export LDBC_SNB_DATAGEN_JAR=$(sbt -batch -error 'print assembly / assemblyOutputPath')
echo "JAR: $LDBC_SNB_DATAGEN_JAR"
ls -la "$LDBC_SNB_DATAGEN_JAR"

echo "==== 9. Patch generate-all.sh: raise Spark heartbeat/network timeouts ===="
# The people4Hops/people2Hops factor computation is heavy enough that an
# executor can occasionally miss Spark's default 10s heartbeat window under
# constrained/emulated environments (e.g. --platform linux/amd64 on Apple
# Silicon), causing an RpcTimeoutException. This doesn't fix the separate
# root-cause issue below, but removes timeouts as a contributing factor.
IMPLS_DIR=/work/ldbc_snb_interactive_v2_impls
if ! grep -q "spark.executor.heartbeatInterval" "${IMPLS_DIR}/scripts/generate-all.sh"; then
  sed -i 's|tools/run.py --cores $(nproc) --parallelism $(nproc) --memory ${LDBC_SNB_DATAGEN_MAX_MEM} --|tools/run.py --cores $(nproc) --parallelism $(nproc) --memory ${LDBC_SNB_DATAGEN_MAX_MEM} --conf spark.executor.heartbeatInterval=60s --conf spark.network.timeout=800s --|' "${IMPLS_DIR}/scripts/generate-all.sh"
fi
grep -n "tools/run.py" "${IMPLS_DIR}/scripts/generate-all.sh"

cd "${IMPLS_DIR}"
git add scripts/generate-all.sh
git -c user.email="you@example.com" -c user.name="setup-script" commit -m "Raise Spark heartbeat/network timeouts for factor generation" || echo "(nothing to commit — already committed)"
cd /work/ldbc_snb_datagen_spark

echo "==== Setup complete. Environment for this shell: ===="
cat << EOF

To generate data, run (adjust SF as needed):

  export SF=3
  export LDBC_SNB_DATAGEN_DIR=/work/ldbc_snb_datagen_spark
  export LDBC_SNB_DATAGEN_MAX_MEM=8G
  export LDBC_SNB_DRIVER_DIR=/work/ldbc_snb_interactive_v2_driver
  export DATA_INPUT_TYPE=parquet
  unset USE_DATAGEN_DOCKER
  export JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64
  export PATH="\$JAVA_HOME/bin:/usr/local/sbt/bin:\$PATH"
  export LDBC_SNB_DATAGEN_JAR=$LDBC_SNB_DATAGEN_JAR

  cd /work/ldbc_snb_interactive_v2_impls
  nohup bash scripts/generate-all.sh > /work/generate.log 2>&1 &
  echo "Started as PID \$!"
  tail -f /work/generate.log

KNOWN OPEN ISSUE (root cause confirmed, not fixed — by design, no exception
handling has been added): the "people4Hops" factor computation in
FactorGenerationStage.scala filters for person-pairs whose shortest path is
EXACTLY 4 hops from a small China-seeded sample. In a small/densely-clustered
synthetic graph, this can genuinely find zero such pairs on some runs (it
depends on the specific random graph Datagen generates). When that count is 0,
Spark's .sample() on an empty DataFrame doesn't throw — it silently produces no
output file at all, with no error and exit code 0. paramgen.py then fails when
it can't find that file:
  "No files found that match the pattern .../people4Hops/*.parquet"
This is NONDETERMINISTIC — rerunning generation (rm -rf out-sf\${SF} first) is
the expected recovery. It is not guaranteed to succeed on any given attempt,
including at SF3. If it keeps failing across several attempts, that's a sign
to reconsider (e.g. patching paramgen to tolerate a missing/empty factor table,
or trying a larger SF) rather than a new bug to chase.
EOF
