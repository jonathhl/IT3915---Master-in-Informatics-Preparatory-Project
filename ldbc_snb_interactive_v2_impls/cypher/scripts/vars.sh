cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

# The container name and ports can be overridden, so a second Neo4j can run next to another user's on the same VM
export NEO4J_CONTAINER_NAME=${NEO4J_CONTAINER_NAME:-snb-interactive-neo4j}
export NEO4J_BOLT_PORT=${NEO4J_BOLT_PORT:-7687}
export NEO4J_HTTP_PORT=${NEO4J_HTTP_PORT:-7474}
export NEO4J_CONTAINER_ROOT=`pwd`/scratch
export NEO4J_DATA_DIR=${NEO4J_CONTAINER_ROOT}/data
# Adjusted for manually downloading graph-data-science and apoc plugins to avoid auto-downloads from Neo4j's plugin repo
export NEO4J_ENV_VARS='--env NEO4J_AUTH=neo4j/admin --env NEO4J_dbms_security_procedures_unrestricted=gds.* --env NEO4J_server_memory_pagecache_size=32g --env NEO4J_server_memory_heap_initial__size=31g --env NEO4J_server_memory_heap_max__size=31g'
export NEO4J_HEADER_DIR=`pwd`/headers
export NEO4J_VERSION=${NEO4J_VERSION:-5.17.0}

if [[ `uname -m` == "arm64" ]]; then
    export NEO4J_DOCKER_PLATFORM_FLAG="--platform linux/arm64"
else
    export NEO4J_DOCKER_PLATFORM_FLAG=""
fi
