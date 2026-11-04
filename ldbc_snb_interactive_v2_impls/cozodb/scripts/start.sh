#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if docker container inspect ${COZODB_CONTAINER_NAME} > /dev/null 2>&1; then
    docker start ${COZODB_CONTAINER_NAME} > /dev/null
else
    if [ ! -d "${COZODB_CSV_DIR:-}" ]; then
        echo "CozoDB CSV directory does not exist. \${COZODB_CSV_DIR} is set to: ${COZODB_CSV_DIR:-}"
        echo "Run '. scripts/use-datagen-data-set.sh' or '. scripts/use-sample-data-set.sh' first"
        exit 1
    fi
    if ! docker image inspect ${COZODB_IMAGE} > /dev/null 2>&1; then
        echo "Docker image ${COZODB_IMAGE} not found, run scripts/build.sh first"
        exit 1
    fi

    # Running as the host user keeps the database files owned by it, so backups are plain copies
    mkdir -p ${COZODB_DATA_DIR}
    docker run \
        --detach \
        --publish=127.0.0.1:${COZODB_PORT}:9070 \
        --user $(id -u):$(id -g) \
        --memory=250g \
        --memory-swap=250g \
        --env MALLOC_ARENA_MAX=4 \
        --volume=${COZODB_DATA_DIR}:${COZODB_DATA_MOUNT} \
        --volume=${COZODB_CSV_DIR}:${COZODB_CSV_MOUNT}:ro \
        --name ${COZODB_CONTAINER_NAME} \
        ${COZODB_IMAGE} > /dev/null
fi

echo -n "Waiting for the database to start ."
until echo '?[x] := x = 1' | cozo_query > /dev/null 2>&1; do
    if [ "$(docker container inspect --format '{{.State.Running}}' ${COZODB_CONTAINER_NAME})" != "true" ]; then
        echo
        echo "Container ${COZODB_CONTAINER_NAME} stopped, its log:"
        docker logs --tail 50 ${COZODB_CONTAINER_NAME}
        exit 1
    fi
    echo -n " ."
    sleep 1
done
echo
echo "Database started."
