#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

# the volume cannot be removed while a container uses it
if docker container inspect ${JANUSGRAPH_CONTAINER_NAME} > /dev/null 2>&1; then
    docker rm --force ${JANUSGRAPH_CONTAINER_NAME} > /dev/null
    echo "Container ${JANUSGRAPH_CONTAINER_NAME} removed."
fi

if docker volume inspect ${JANUSGRAPH_DATA_VOLUME} > /dev/null 2>&1; then
    docker volume rm ${JANUSGRAPH_DATA_VOLUME} > /dev/null
    echo "Volume ${JANUSGRAPH_DATA_VOLUME} removed."
else
    echo "No volume ${JANUSGRAPH_DATA_VOLUME} found"
fi
