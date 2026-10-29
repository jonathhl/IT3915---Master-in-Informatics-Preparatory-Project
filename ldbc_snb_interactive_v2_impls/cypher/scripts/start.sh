#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

if [ ! -d ${NEO4J_DATA_DIR} ]; then
    echo "Neo4j data directory does not exist"
    exit 1
fi

# Neo4j itself listens on NEO4J_HTTP_PORT/NEO4J_BOLT_PORT (not only the published ports), so the ports
# also change when NEO4J_ENV_VARS contains --network host, where --publish is ignored
docker run --rm \
    --user="$(id -u):$(id -g)" \
    --publish=${NEO4J_HTTP_PORT}:${NEO4J_HTTP_PORT} \
    --publish=${NEO4J_BOLT_PORT}:${NEO4J_BOLT_PORT} \
    --detach \
    --ulimit nofile=40000:40000 \
    ${NEO4J_ENV_VARS} \
    --volume=${NEO4J_DATA_DIR}:/data:z \
    --volume=${NEO4J_CONTAINER_ROOT}/logs:/logs:z \
    --volume=${NEO4J_CONTAINER_ROOT}/plugins:/plugins:z \
    --env NEO4J_PLUGINS='["apoc", "graph-data-science"]' \
    --env NEO4J_AUTH=none \
    --env NEO4J_server_http_listen__address=:${NEO4J_HTTP_PORT} \
    --env NEO4J_server_bolt_listen__address=:${NEO4J_BOLT_PORT} \
    --name ${NEO4J_CONTAINER_NAME} \
    ${NEO4J_DOCKER_PLATFORM_FLAG} \
    neo4j:${NEO4J_VERSION}

echo -n "Waiting for the database to start ."
until docker exec --interactive --tty ${NEO4J_CONTAINER_NAME} cypher-shell -a bolt://localhost:${NEO4J_BOLT_PORT} "RETURN 'Database has started successfully' AS message" > /dev/null 2>&1; do
    echo -n " ."
    sleep 1
done
echo
echo "Database started."
