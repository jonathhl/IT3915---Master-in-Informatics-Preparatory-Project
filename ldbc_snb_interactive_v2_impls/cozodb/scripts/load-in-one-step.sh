#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ ! -d "${COZODB_CSV_DIR:-}" ]; then
    echo "CozoDB CSV directory does not exist. \${COZODB_CSV_DIR} is set to: ${COZODB_CSV_DIR:-}"
    exit 1
fi

if find "${COZODB_CSV_DIR}" -type f -name "*.gz" | grep -q .; then
    echo "Found .gz files in ${COZODB_CSV_DIR}. CozoDB's CsvReader needs uncompressed CSV files."
    exit 1
fi

echo "==============================================================================="
echo "Loading the CozoDB database"
echo "-------------------------------------------------------------------------------"
echo "COZODB_IMAGE: ${COZODB_IMAGE}"
echo "COZODB_CONTAINER_NAME: ${COZODB_CONTAINER_NAME}"
echo "COZODB_CSV_DIR (on the host machine):"
echo "  ${COZODB_CSV_DIR}"
echo "COZODB_BACKUP_DIR (on the host machine):"
echo "  ${COZODB_BACKUP_DIR}"
echo "COZODB_DATA_DIR (on the host machine):"
echo "  ${COZODB_DATA_DIR}"
echo "==============================================================================="

scripts/stop.sh
scripts/delete-database.sh
scripts/start.sh
scripts/create-schema.sh
scripts/load-data.sh
scripts/create-indices.sh
