#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ ! -d "${TIGERGRAPH_CSV_DIR:-}" ]; then
    echo "TigerGraph CSV directory does not exist. \${TIGERGRAPH_CSV_DIR} is set to: ${TIGERGRAPH_CSV_DIR:-}"
    exit 1
fi

if find "${TIGERGRAPH_CSV_DIR}" -type f -name "*.gz" | grep -q .; then
    echo "Found .gz files in ${TIGERGRAPH_CSV_DIR}. TigerGraph needs uncompressed CSV files."
    exit 1
fi

echo "==============================================================================="
echo "Loading the TigerGraph database"
echo "-------------------------------------------------------------------------------"
echo "TIGERGRAPH_IMAGE: ${TIGERGRAPH_IMAGE}"
echo "TIGERGRAPH_CONTAINER_NAME: ${TIGERGRAPH_CONTAINER_NAME}"
echo "TIGERGRAPH_CSV_DIR (on the host machine):"
echo "  ${TIGERGRAPH_CSV_DIR}"
echo "TIGERGRAPH_BACKUP_DIR (on the host machine):"
echo "  ${TIGERGRAPH_BACKUP_DIR}"
echo "TIGERGRAPH_DATA_DIR (on the host machine):"
echo "  ${TIGERGRAPH_DATA_DIR}"
echo "==============================================================================="

scripts/stop.sh
scripts/delete-database.sh
scripts/start.sh
scripts/create-schema.sh
scripts/load-data.sh
scripts/install-queries.sh