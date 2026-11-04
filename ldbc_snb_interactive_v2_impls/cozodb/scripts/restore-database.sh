#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ -z "$(ls -A "${COZODB_BACKUP_DIR}" 2>/dev/null)" ]; then
    echo "No backup found in ${COZODB_BACKUP_DIR}, run scripts/backup-database.sh first" >&2
    exit 1
fi

scripts/stop.sh
mkdir -p "${COZODB_DATA_DIR}"
find "${COZODB_DATA_DIR}" -mindepth 1 -delete
cp -a "${COZODB_BACKUP_DIR}/." "${COZODB_DATA_DIR}/"
scripts/start.sh
