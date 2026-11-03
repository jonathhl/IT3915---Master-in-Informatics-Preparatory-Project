#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ ! -d ${NEBULA_BACKUP_DIR} ]; then
    echo "No backup found in ${NEBULA_BACKUP_DIR}, run scripts/backup-database.sh first" >&2
    exit 1
fi

scripts/stop.sh
rm -rf ${NEBULA_DATA_DIR}
cp -r ${NEBULA_BACKUP_DIR} ${NEBULA_DATA_DIR}
echo "Database restored from ${NEBULA_BACKUP_DIR}."
scripts/start.sh
