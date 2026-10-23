#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ ! -d ${JANUSGRAPH_BACKUP_DIR} ]; then
    echo "No backup found in ${JANUSGRAPH_BACKUP_DIR}, run scripts/backup-database.sh first" >&2
    exit 1
fi

scripts/stop.sh
rm -rf ${JANUSGRAPH_DATA_DIR}
cp -r ${JANUSGRAPH_BACKUP_DIR} ${JANUSGRAPH_DATA_DIR}
echo "Database restored from ${JANUSGRAPH_BACKUP_DIR}."
scripts/start.sh
