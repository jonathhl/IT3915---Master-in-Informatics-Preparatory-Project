#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if docker container inspect ${TIGERGRAPH_CONTAINER_NAME} > /dev/null 2>&1; then
    docker start ${TIGERGRAPH_CONTAINER_NAME} > /dev/null
else
    if [ ! -d "${TIGERGRAPH_CSV_DIR:-}" ]; then
        echo "TigerGraph CSV directory does not exist. \${TIGERGRAPH_CSV_DIR} is set to: ${TIGERGRAPH_CSV_DIR:-}"
        echo "Run '. scripts/use-datagen-data-set.sh' or '. scripts/use-sample-data-set.sh' first"
        exit 1
    fi
    mkdir -p ${TIGERGRAPH_DATA_DIR}
    if [ ! -f "${TIGERGRAPH_DATA_DIR}/.installed" ]; then
        docker run --rm --user root --entrypoint bash \
            --volume=${TIGERGRAPH_DATA_DIR}:/seed \
            ${TIGERGRAPH_DOCKER_PLATFORM_FLAG} \
            ${TIGERGRAPH_IMAGE} -c "find /seed -mindepth 1 -delete && cp -a ${TIGERGRAPH_USER_HOME}/. /seed/ && chown tigergraph:tigergraph /seed && touch /seed/.installed"
    fi

    mkdir -p ${TIGERGRAPH_BACKUP_DIR}
    docker run \
        --detach \
        --publish=9000:9000 \
        --publish=14240:14240 \
        --ulimit nofile=1000000:1000000 \
        --hostname ${TIGERGRAPH_CONTAINER_NAME} \
        --volume=${TIGERGRAPH_DATA_DIR}:${TIGERGRAPH_USER_HOME} \
        --volume=${TIGERGRAPH_BACKUP_DIR}:${TIGERGRAPH_BACKUP_MOUNT} \
        --volume=${TIGERGRAPH_CSV_DIR}:${TIGERGRAPH_CSV_MOUNT}:ro \
        --volume=${TIGERGRAPH_DDL_DIR}:${TIGERGRAPH_DDL_MOUNT}:ro \
        --volume=${TIGERGRAPH_QUERIES_DIR}:${TIGERGRAPH_QUERIES_MOUNT}:ro \
        --name ${TIGERGRAPH_CONTAINER_NAME} \
        ${TIGERGRAPH_DOCKER_PLATFORM_FLAG} \
        ${TIGERGRAPH_IMAGE}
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