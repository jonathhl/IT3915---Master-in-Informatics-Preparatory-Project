cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

export JANUSGRAPH_CONTAINER_NAME=${JANUSGRAPH_CONTAINER_NAME:-snb-interactive-janusgraph}
export JANUSGRAPH_CONTAINER_ROOT=`pwd`/scratch
export JANUSGRAPH_VERSION=${JANUSGRAPH_VERSION:-1.1.0}
export JANUSGRAPH_IMAGE=${JANUSGRAPH_IMAGE:-janusgraph/janusgraph:${JANUSGRAPH_VERSION}}
export JANUSGRAPH_HOME=/opt/janusgraph
export JANUSGRAPH_DDL_DIR=`pwd`/ddl
export JANUSGRAPH_DDL_MOUNT=/tmp/ddl

# BerkeleyDB storage (embedded in the JanusGraph Server process, single VM).
# The database files live in a named Docker volume, so they survive stopping and removing the container.
# A named volume is used instead of a host folder, because the image runs as the janusgraph user (uid 999).
export JANUSGRAPH_PROPS_TEMPLATE=berkeleyje
export JANUSGRAPH_DATA_VOLUME=${JANUSGRAPH_DATA_VOLUME:-snb-interactive-janusgraph-data}
export JANUSGRAPH_DATA_MOUNT=/var/lib/janusgraph

export JANUSGRAPH_PORT=${JANUSGRAPH_PORT:-8182}
# JVM heap of the server; BerkeleyDB uses 65% of it as its cache by default. Set this to fit the VM.
export JANUSGRAPH_HEAP_SIZE=${JANUSGRAPH_HEAP_SIZE:-4g}
# maximum run time of one query in ms (the image default of 30 s is too low for complex queries on larger SFs)
export JANUSGRAPH_EVALUATION_TIMEOUT=${JANUSGRAPH_EVALUATION_TIMEOUT:-600000}
# how long start.sh waits for the server before giving up, in seconds
export JANUSGRAPH_STARTUP_TIMEOUT=${JANUSGRAPH_STARTUP_TIMEOUT:-300}
# extra "docker run" flags, e.g. JANUSGRAPH_ENV_VARS="--env gremlinserver.gremlinPool=16"
export JANUSGRAPH_ENV_VARS=${JANUSGRAPH_ENV_VARS:-}
