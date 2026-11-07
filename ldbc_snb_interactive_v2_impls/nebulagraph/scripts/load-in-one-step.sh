#!/usr/bin/env bash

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

echo "==============================================================================="
echo "Loading the NebulaGraph database"
echo "-------------------------------------------------------------------------------"
echo "NEBULA_VERSION: ${NEBULA_VERSION}"
echo "NEBULA_SPACE: ${NEBULA_SPACE} (${NEBULA_PARTITIONS} partitions)"
echo "NEBULA_DATA_DIR (on the host machine):"
echo "  ${NEBULA_DATA_DIR}"
echo "NEBULA_CSV_DIR (on the host machine):"
echo "  ${NEBULA_CSV_DIR}"
echo "==============================================================================="

# delete-database.sh also removes running containers; it keeps the encoded CSV files
scripts/delete-database.sh
scripts/start.sh
scripts/create-schema.sh
scripts/load-data.sh
