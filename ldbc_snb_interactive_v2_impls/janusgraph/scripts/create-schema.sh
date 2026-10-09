#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

# copy the DDL files into the running container
docker exec ${JANUSGRAPH_CONTAINER_NAME} mkdir -p ${JANUSGRAPH_DDL_MOUNT}
docker cp ${JANUSGRAPH_DDL_DIR}/. ${JANUSGRAPH_CONTAINER_NAME}:${JANUSGRAPH_DDL_MOUNT}

# send schema.groovy to the JanusGraph Server through the Gremlin Console
docker exec --workdir ${JANUSGRAPH_HOME} ${JANUSGRAPH_CONTAINER_NAME} \
    bin/gremlin.sh -e ${JANUSGRAPH_DDL_MOUNT}/submit-script.groovy ${JANUSGRAPH_DDL_MOUNT}/schema.groovy

echo "Schema created."
