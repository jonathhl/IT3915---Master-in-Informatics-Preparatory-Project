#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ ! -d "${JANUSGRAPH_CSV_DIR:-}/initial_snapshot" ]; then
    echo "No initial_snapshot directory found in JANUSGRAPH_CSV_DIR. \${JANUSGRAPH_CSV_DIR} is set to: ${JANUSGRAPH_CSV_DIR:-}"
    echo "Run '. scripts/use-datagen-data-set.sh' or '. scripts/use-sample-data-set.sh' first"
    exit 1
fi
# docker needs an absolute path, otherwise it treats the argument as the name of a volume
CSV_DIR=$(cd "${JANUSGRAPH_CSV_DIR}" && pwd)

if [ ! -d ${JANUSGRAPH_DATA_DIR} ]; then
    echo "Data directory ${JANUSGRAPH_DATA_DIR} does not exist. Run scripts/start.sh and scripts/create-schema.sh first"
    exit 1
fi

# BerkeleyDB can only be opened by one process, so the server has to be stopped while the loader runs
scripts/stop.sh

# The loader runs in a temporary container of the same image, with the same data directory, as the host user
# (like the server, see start.sh).
# The command is not "janusgraph", so the image's entrypoint runs it directly instead of starting the server.
# load-data.groovy is run as a normal Groovy script with the JanusGraph jars on the classpath. (The Gremlin
# Console, bin/gremlin.sh -e, runs a file statement by statement, which breaks scripts that define variables.)
docker run --rm \
    --name ${JANUSGRAPH_CONTAINER_NAME}-loader \
    --user=${JANUSGRAPH_DOCKER_USER} \
    --volume=${JANUSGRAPH_DATA_DIR}:${JANUSGRAPH_DATA_MOUNT}:z \
    --volume=${CSV_DIR}:${JANUSGRAPH_CSV_MOUNT}:ro \
    --volume=${JANUSGRAPH_DDL_DIR}:${JANUSGRAPH_DDL_MOUNT}:ro \
    ${JANUSGRAPH_IMAGE} \
    java -Xms${JANUSGRAPH_LOADER_HEAP_SIZE} -Xmx${JANUSGRAPH_LOADER_HEAP_SIZE} -Duser.home=/tmp \
        -cp "${JANUSGRAPH_HOME}/lib/*" groovy.ui.GroovyMain ${JANUSGRAPH_DDL_MOUNT}/load-data.groovy \
        ${JANUSGRAPH_CSV_MOUNT} ${JANUSGRAPH_DATA_MOUNT} ${JANUSGRAPH_LOADER_THREADS} ${JANUSGRAPH_LOADER_BATCH_SIZE}

scripts/start.sh
