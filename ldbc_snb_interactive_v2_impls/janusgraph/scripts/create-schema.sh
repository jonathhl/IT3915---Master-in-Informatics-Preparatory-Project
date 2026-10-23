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
# The console runs as the image's janusgraph user: the container itself runs as the host user (see start.sh), which has
# no name inside the container, and the console's Hadoop plugin fails for a user without a name. The console only
# talks to the server over the network, so it does not touch the data directory.
docker exec --user janusgraph --workdir ${JANUSGRAPH_HOME} ${JANUSGRAPH_CONTAINER_NAME} \
    bin/gremlin.sh -e ${JANUSGRAPH_DDL_MOUNT}/submit-script.groovy ${JANUSGRAPH_DDL_MOUNT}/schema.groovy

echo "Schema created."
