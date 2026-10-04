#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if docker container inspect ${TIGERGRAPH_CONTAINER_NAME} > /dev/null 2>&1; then
    tg_gadmin stop all -y || true
    docker stop --time 60 ${TIGERGRAPH_CONTAINER_NAME}
else
    echo "No container ${TIGERGRAPH_CONTAINER_NAME} found"
fi
