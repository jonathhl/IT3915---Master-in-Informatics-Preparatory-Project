#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ "$(docker container inspect --format '{{.State.Running}}' ${JANUSGRAPH_CONTAINER_NAME} 2>/dev/null)" == "true" ]; then
    echo "Container ${JANUSGRAPH_CONTAINER_NAME} is already running."
    exit 0
fi
# a stopped container left over from a crash: remove it, the data is kept in JANUSGRAPH_DATA_DIR
docker rm ${JANUSGRAPH_CONTAINER_NAME} > /dev/null 2>&1 || true

# created here, as the host user; if docker created it, it would belong to root
mkdir -p ${JANUSGRAPH_DATA_DIR}

# Configuration is passed as environment variables, which the image's entrypoint writes into its config files:
#   JANUS_PROPS_TEMPLATE    - berkeleyje: BerkeleyDB storage without an index backend (no Lucene/Elasticsearch)
#   JANUS_DATA_DIR          - the entrypoint sets the owner and permissions of this directory, which is our bind mount
#   JANUS_CONFIG_DIR        - where the entrypoint writes the config files (see JANUSGRAPH_CONFIG_MOUNT in vars.sh);
#                             gremlinserver.graphs.graph must point to the properties file in it
#   JANUS_STORAGE_TIMEOUT   - empty: skip the entrypoint's "waiting for storage" step. It is meant for external
#                             storage (e.g. Cassandra); BerkeleyDB runs inside the server. It also uses the Gremlin
#                             Console, which fails for a user that has no name in the container (see create-schema.sh).
#   janusgraph.*            - lines in janusgraph.properties
#       schema.default=none - do not create labels/properties automatically, so a typo in a query or the
#                             loader gives an error instead of silently adding a new type to the schema
#       storage.berkeleyje.isolation-level=READ_COMMITTED
#                           - read locks are released right after each read instead of at the end of the
#                             transaction (the default REPEATABLE_READ), so long read queries do not make
#                             concurrent inserts/deletes fail with "Lock expired" during the benchmark.
#                             Neo4j's default isolation level is also read committed.
#   gremlinserver.*         - keys in janusgraph-server.yaml
#   JAVA_OPTIONS            - added after the image's jvm-11.options, so these heap settings win
docker run \
    --detach \
    --user=${JANUSGRAPH_DOCKER_USER} \
    --publish=${JANUSGRAPH_PORT}:8182 \
    --ulimit nofile=40000:40000 \
    --volume=${JANUSGRAPH_DATA_DIR}:${JANUSGRAPH_DATA_MOUNT}:z \
    --env JANUS_PROPS_TEMPLATE=${JANUSGRAPH_PROPS_TEMPLATE} \
    --env JANUS_DATA_DIR=${JANUSGRAPH_DATA_MOUNT} \
    --env JANUS_CONFIG_DIR=${JANUSGRAPH_CONFIG_MOUNT} \
    --env JANUS_STORAGE_TIMEOUT= \
    --env gremlinserver.graphs.graph=${JANUSGRAPH_CONFIG_MOUNT}/janusgraph.properties \
    --env janusgraph.schema.default=none \
    --env janusgraph.storage.berkeleyje.isolation-level=READ_COMMITTED \
    --env janusgraph.storage.parallel-backend-ops=false \
    --env gremlinserver.evaluationTimeout=${JANUSGRAPH_EVALUATION_TIMEOUT} \
    --env JAVA_OPTIONS="-Xms${JANUSGRAPH_HEAP_SIZE} -Xmx${JANUSGRAPH_HEAP_SIZE}" \
    ${JANUSGRAPH_ENV_VARS} \
    --name ${JANUSGRAPH_CONTAINER_NAME} \
    ${JANUSGRAPH_IMAGE} > /dev/null

# The server logs "Channel started at port 8182" once the graph is open and it accepts connections.
# (Checking the published port from the host is not enough: Docker accepts the connection before the server is up.)
echo -n "Waiting for the database to start ."
SECONDS=0
until docker logs ${JANUSGRAPH_CONTAINER_NAME} 2>&1 | grep -q "Channel started at port 8182"; do
    if [ "$(docker container inspect --format '{{.State.Running}}' ${JANUSGRAPH_CONTAINER_NAME})" != "true" ]; then
        echo
        echo "Container ${JANUSGRAPH_CONTAINER_NAME} stopped during startup. Last log lines:"
        docker logs --tail 30 ${JANUSGRAPH_CONTAINER_NAME}
        exit 1
    fi
    if [ ${SECONDS} -ge ${JANUSGRAPH_STARTUP_TIMEOUT} ]; then
        echo
        echo "JanusGraph did not start within ${JANUSGRAPH_STARTUP_TIMEOUT} s. See: docker logs ${JANUSGRAPH_CONTAINER_NAME}"
        exit 1
    fi
    echo -n " ."
    sleep 1
done
echo
echo "Database started."
