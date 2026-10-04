#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if ! tg_root "[ -n \"\$(ls -A ${TIGERGRAPH_BACKUP_MOUNT})\" ]"; then
    echo "No backup found in ${TIGERGRAPH_BACKUP_VOLUME}, run scripts/backup-database.sh first" >&2
    exit 1
fi

DATA_ROOT=$(tg_gadmin config get System.DataRoot)
: "${DATA_ROOT:?Could not read System.DataRoot from TigerGraph}"

tg_gadmin stop all -y
tg_root "find ${DATA_ROOT} -mindepth 1 -delete && cp -a ${TIGERGRAPH_BACKUP_MOUNT}/. ${DATA_ROOT}/ && chown -R tigergraph:tigergraph ${DATA_ROOT}"
tg_gadmin start all