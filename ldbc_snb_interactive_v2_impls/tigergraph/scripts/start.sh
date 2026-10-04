#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if docker container inspect ${TIGERGRAPH_CONTAINER_NAME} > /dev/null 2>&1; then
    docker start ${TIGERGRAPH_CONTAINER_NAME} > /dev/null
else
    mkdir -p ${TIGERGRAPH_BACKUP_DIR}
    docker run \
        --detach \
        --publish=9000:9000 \
        --publish=14240:14240 \
        --ulimit nofile=1000000:1000000 \
        --volume=${TIGERGRAPH_BACKUP_DIR}:${TIGERGRAPH_BACKUP_MOUNT} \
        --name ${TIGERGRAPH_CONTAINER_NAME} \
        ${TIGERGRAPH_DOCKER_PLATFORM_FLAG} \
        ${TIGERGRAPH_IMAGE} \\
        --volume=${TIGERGRAPH_CSV_DIR}:${TIGERGRAPH_CSV_MOUNT}:ro \
        --volume=${TIGERGRAPH_DDL_DIR}:${TIGERGRAPH_DDL_MOUNT}:ro \
fi

echo -n "Waiting for the container to start ."
until tg_gadmin version > /dev/null 2>&1; do
    echo -n " ."
    sleep 1
done
echo

tg_gadmin start all

echo -n "Waiting for the database to start ."
until docker exec ${TIGERGRAPH_CONTAINER_NAME} curl --silent --fail http://localhost:9000/echo > /dev/null 2>&1; do
    echo -n " ."
    sleep 1
done
echo
echo "Database started."
