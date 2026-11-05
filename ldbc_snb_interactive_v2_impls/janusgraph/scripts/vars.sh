cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

export JANUSGRAPH_CONTAINER_NAME=${JANUSGRAPH_CONTAINER_NAME:-snb-interactive-janusgraph}
export JANUSGRAPH_CONTAINER_ROOT=${JANUSGRAPH_CONTAINER_ROOT:-`pwd`/scratch}
export JANUSGRAPH_VERSION=${JANUSGRAPH_VERSION:-1.1.0}
export JANUSGRAPH_IMAGE=${JANUSGRAPH_IMAGE:-janusgraph/janusgraph:${JANUSGRAPH_VERSION}}
export JANUSGRAPH_HOME=/opt/janusgraph
export JANUSGRAPH_DDL_DIR=`pwd`/ddl
export JANUSGRAPH_DDL_MOUNT=/tmp/ddl

# BerkeleyDB storage (embedded in the JanusGraph Server process, single VM).
# The database files are stored on the host (bind mount), like scratch/data in the Cypher implementation,
# so they are not kept inside Docker and survive stopping and removing the container.
export JANUSGRAPH_PROPS_TEMPLATE=berkeleyje
export JANUSGRAPH_DATA_DIR=${JANUSGRAPH_CONTAINER_ROOT}/data
# storage.directory of the berkeleyje template in the image
export JANUSGRAPH_DATA_MOUNT=/var/lib/janusgraph/data
# The containers run as the host user (not the image's janusgraph user), so the files in JANUSGRAPH_DATA_DIR
# belong to you and can be deleted without sudo. That user cannot write to the image's config directory
# (/etc/opt/janusgraph), so the generated config files are written here instead.
export JANUSGRAPH_CONFIG_MOUNT=/tmp/janusgraph-config
export JANUSGRAPH_DOCKER_USER="$(id -u):$(id -g)"

export JANUSGRAPH_PORT=${JANUSGRAPH_PORT:-8182}
# JVM heap of the server; BerkeleyDB uses 65% of it as its cache by default. Set this to fit the VM.
export JANUSGRAPH_HEAP_SIZE=${JANUSGRAPH_HEAP_SIZE:-100g}
# maximum run time of one query in ms (the image default of 30 s is too low for complex queries on larger SFs)
export JANUSGRAPH_EVALUATION_TIMEOUT=${JANUSGRAPH_EVALUATION_TIMEOUT:-600000}
# how long start.sh waits for the server before giving up, in seconds
export JANUSGRAPH_STARTUP_TIMEOUT=${JANUSGRAPH_STARTUP_TIMEOUT:-300}
# extra "docker run" flags, e.g. JANUSGRAPH_ENV_VARS="--env gremlinserver.gremlinPool=16"
export JANUSGRAPH_ENV_VARS=${JANUSGRAPH_ENV_VARS:-}

# Data loading (scripts/load-data.sh). JANUSGRAPH_CSV_DIR is set by use-datagen-data-set.sh or use-sample-data-set.sh.
export JANUSGRAPH_CSV_MOUNT=/tmp/csv
# the loader keeps a map from LDBC id to vertex id for all vertices, so it needs more heap than the server on large SFs
export JANUSGRAPH_LOADER_HEAP_SIZE=${JANUSGRAPH_LOADER_HEAP_SIZE:-8g}
export JANUSGRAPH_LOADER_THREADS=${JANUSGRAPH_LOADER_THREADS:-8}
# rows per transaction
export JANUSGRAPH_LOADER_BATCH_SIZE=${JANUSGRAPH_LOADER_BATCH_SIZE:-10000}

# a copy of JANUSGRAPH_DATA_DIR, made by backup-database.sh and copied back by restore-database.sh
export JANUSGRAPH_BACKUP_DIR=${JANUSGRAPH_CONTAINER_ROOT}/backup-data
