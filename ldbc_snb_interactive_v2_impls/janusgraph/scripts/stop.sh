#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if docker container inspect ${JANUSGRAPH_CONTAINER_NAME} > /dev/null 2>&1; then
    # give the server time to close BerkeleyDB cleanly (otherwise it runs recovery on the next start)
    docker stop --time 60 ${JANUSGRAPH_CONTAINER_NAME} > /dev/null
    # the container holds no data (that is in JANUSGRAPH_DATA_DIR on the host), so it is removed and start.sh always creates
    # a new one with the current settings from vars.sh
    docker rm ${JANUSGRAPH_CONTAINER_NAME} > /dev/null
    echo "Container ${JANUSGRAPH_CONTAINER_NAME} stopped."
else
    echo "No container ${JANUSGRAPH_CONTAINER_NAME} found"
fi
