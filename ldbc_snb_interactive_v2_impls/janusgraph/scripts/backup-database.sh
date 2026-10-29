#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ ! -d ${JANUSGRAPH_DATA_DIR} ]; then
    echo "Data directory ${JANUSGRAPH_DATA_DIR} does not exist, nothing to back up" >&2
    exit 1
fi

# stopped, so BerkeleyDB has written everything to its files and they do not change during the copy
scripts/stop.sh
rm -rf ${JANUSGRAPH_BACKUP_DIR}
cp -r ${JANUSGRAPH_DATA_DIR} ${JANUSGRAPH_BACKUP_DIR}
echo "Database copied to ${JANUSGRAPH_BACKUP_DIR}."
scripts/start.sh
