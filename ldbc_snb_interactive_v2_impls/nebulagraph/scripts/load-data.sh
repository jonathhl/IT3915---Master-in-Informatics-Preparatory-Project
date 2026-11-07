#!/usr/bin/env bash

# Loads the initial snapshot into the graph space. The database must be running and the schema created
# (scripts/start.sh and scripts/create-schema.sh), and the graph space must be empty.
#   1. encode-csv.py writes the CSV files with encoded VIDs to NEBULA_ENCODED_CSV_DIR (skipped if they already
#      exist for this data set)
#   2. NebulaGraph Importer loads them, configured by ddl/importer.yaml
#   3. the number of vertices and edges in the database is compared with the CSV files

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ ! -d "${NEBULA_CSV_DIR:-}/initial_snapshot" ]; then
    echo "No initial_snapshot directory found in NEBULA_CSV_DIR. \${NEBULA_CSV_DIR} is set to: ${NEBULA_CSV_DIR:-}"
    echo "Run '. scripts/use-datagen-data-set.sh' first"
    exit 1
fi
CSV_DIR=$(cd "${NEBULA_CSV_DIR}" && pwd)

if ! scripts/console.sh -e 'SHOW SPACES' 2>&1 | grep -q "\"${NEBULA_SPACE}\""; then
    echo "Graph space ${NEBULA_SPACE} does not exist. Run scripts/start.sh and scripts/create-schema.sh first"
    exit 1
fi
VERTICES=$(scripts/stats.sh | grep '^Space|vertices|' | cut -d'|' -f3)
if [ "${VERTICES}" != "0" ]; then
    echo "Graph space ${NEBULA_SPACE} already contains ${VERTICES} vertices. Run scripts/delete-database.sh,"
    echo "scripts/start.sh and scripts/create-schema.sh first, or use scripts/load-in-one-step.sh."
    exit 1
fi

# ---------------------------------------------------------------- 1. encode
# The marker file names the data set the encoded files were made from. It is written last, so files left
# by an interrupted run are not reused.
MARKER=${NEBULA_ENCODED_CSV_DIR}/source.txt
if [ -f ${MARKER} ] && [ "$(cat ${MARKER})" == "${CSV_DIR}" ]; then
    echo "Using the encoded CSV files in ${NEBULA_ENCODED_CSV_DIR} (made from ${CSV_DIR})"
else
    echo "Encoding ${CSV_DIR} into ${NEBULA_ENCODED_CSV_DIR} ..."
    rm -rf ${NEBULA_ENCODED_CSV_DIR}
    SECONDS=0
    python3 scripts/encode-csv.py ${CSV_DIR} ${NEBULA_ENCODED_CSV_DIR}
    echo "${CSV_DIR}" > ${MARKER}
    echo "Encoded in ${SECONDS} s."
fi

# ---------------------------------------------------------------- 2. import
# importer.yaml contains placeholders for the settings from vars.sh
CONFIG_FILE=${NEBULA_CONTAINER_ROOT}/importer.yaml
sed -e "s|__NEBULA_SPACE__|${NEBULA_SPACE}|" \
    -e "s|__NEBULA_USER__|${NEBULA_USER}|" \
    -e "s|__NEBULA_PASSWORD__|${NEBULA_PASSWORD}|" \
    ddl/importer.yaml > ${CONFIG_FILE}

# The Importer runs in a temporary container on the cluster's network (it connects to graphd:9669),
# as the host user, with the encoded CSV files mounted read-only.
echo "Importing with ${NEBULA_IMPORTER_IMAGE} ..."
SECONDS=0
docker run --rm \
    --name ${NEBULA_PROJECT_NAME}-importer \
    --user=${NEBULA_DOCKER_USER} \
    --network ${NEBULA_NETWORK} \
    --volume=${NEBULA_ENCODED_CSV_DIR}:${NEBULA_CSV_MOUNT}:ro \
    --volume=${CONFIG_FILE}:/config/importer.yaml:ro \
    ${NEBULA_IMPORTER_IMAGE} \
    --config /config/importer.yaml
echo "Imported in ${SECONDS} s."
rm ${CONFIG_FILE}

# ---------------------------------------------------------------- 3. check
echo "Comparing the database with the CSV files ..."
scripts/stats.sh | python3 scripts/check-counts.py ${NEBULA_ENCODED_CSV_DIR}/expected-counts.json
