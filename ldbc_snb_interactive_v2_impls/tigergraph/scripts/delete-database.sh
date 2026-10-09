#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if docker container inspect ${TIGERGRAPH_CONTAINER_NAME} > /dev/null 2>&1; then
    docker rm --force --volumes ${TIGERGRAPH_CONTAINER_NAME} > /dev/null
    echo "Container ${TIGERGRAPH_CONTAINER_NAME} removed."
else
    echo "No container ${TIGERGRAPH_CONTAINER_NAME} found"
fi

if [ -d "${TIGERGRAPH_DATA_DIR}" ]; then
    docker run --rm --user root --entrypoint bash \
        --volume=${TIGERGRAPH_DATA_DIR}:/data \
        ${TIGERGRAPH_DOCKER_PLATFORM_FLAG} \
        ${TIGERGRAPH_IMAGE} -c "find /data -mindepth 1 -delete"
fi