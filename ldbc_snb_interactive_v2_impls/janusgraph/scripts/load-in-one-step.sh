#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ ! -d "${JANUSGRAPH_CSV_DIR:-}/initial_snapshot" ]; then
    echo "No initial_snapshot directory found in JANUSGRAPH_CSV_DIR. \${JANUSGRAPH_CSV_DIR} is set to: ${JANUSGRAPH_CSV_DIR:-}"
    echo "Run '. scripts/use-datagen-data-set.sh' or '. scripts/use-sample-data-set.sh' first"
    exit 1
fi

echo "==============================================================================="
echo "Loading the JanusGraph database"
echo "-------------------------------------------------------------------------------"
echo "JANUSGRAPH_IMAGE: ${JANUSGRAPH_IMAGE}"
echo "JANUSGRAPH_CONTAINER_NAME: ${JANUSGRAPH_CONTAINER_NAME}"
echo "JANUSGRAPH_DATA_DIR (on the host machine):"
echo "  ${JANUSGRAPH_DATA_DIR}"
echo "JANUSGRAPH_CSV_DIR (on the host machine):"
echo "  ${JANUSGRAPH_CSV_DIR}"
echo "==============================================================================="

# delete-database.sh also removes a running container
scripts/delete-database.sh
# the schema is created through the server, then load-data.sh stops it, loads offline and starts it again
scripts/start.sh
scripts/create-schema.sh
scripts/load-data.sh
