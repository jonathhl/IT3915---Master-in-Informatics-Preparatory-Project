#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

# BerkeleyDB must not be running while its files are deleted
if docker container inspect ${JANUSGRAPH_CONTAINER_NAME} > /dev/null 2>&1; then
    docker rm --force ${JANUSGRAPH_CONTAINER_NAME} > /dev/null
    echo "Container ${JANUSGRAPH_CONTAINER_NAME} removed."
fi

rm -rf ${JANUSGRAPH_DATA_DIR}
echo "Data directory ${JANUSGRAPH_DATA_DIR} removed."
