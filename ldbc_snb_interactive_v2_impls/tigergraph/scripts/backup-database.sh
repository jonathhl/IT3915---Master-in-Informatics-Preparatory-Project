#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

DATA_ROOT=$(tg_gadmin config get System.DataRoot)
: "${DATA_ROOT:?Could not read System.DataRoot from TigerGraph}"

tg_gadmin stop all -y
tg_root "find ${TIGERGRAPH_BACKUP_MOUNT} -mindepth 1 -delete && cp -a ${DATA_ROOT}/. ${TIGERGRAPH_BACKUP_MOUNT}/ && chown -R $(id -u):$(id -g) ${TIGERGRAPH_BACKUP_MOUNT}"
tg_gadmin start all
