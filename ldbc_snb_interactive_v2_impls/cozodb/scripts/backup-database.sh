#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ ! -d "${COZODB_DATA_DIR}" ]; then
    echo "No database found in ${COZODB_DATA_DIR}, run scripts/load-in-one-step.sh first" >&2
    exit 1
fi

# RocksDB is copied while the server is stopped, so the copy is consistent
scripts/stop.sh
mkdir -p "${COZODB_BACKUP_DIR}"
find "${COZODB_BACKUP_DIR}" -mindepth 1 -delete
cp -a "${COZODB_DATA_DIR}/." "${COZODB_BACKUP_DIR}/"
scripts/start.sh
