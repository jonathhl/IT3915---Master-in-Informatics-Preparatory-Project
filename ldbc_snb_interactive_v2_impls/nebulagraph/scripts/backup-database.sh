#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ ! -d ${NEBULA_DATA_DIR} ]; then
    echo "Data directory ${NEBULA_DATA_DIR} does not exist, nothing to back up" >&2
    exit 1
fi

# stopped, so RocksDB has written everything to its files and they do not change during the copy.
# Both metad (schema, cluster) and storaged (graph data) are copied: they must match each other.
scripts/stop.sh
rm -rf ${NEBULA_BACKUP_DIR}
cp -r ${NEBULA_DATA_DIR} ${NEBULA_BACKUP_DIR}
echo "Database copied to ${NEBULA_BACKUP_DIR}."
scripts/start.sh
