cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

# Docker Compose project; the containers are called ${NEBULA_PROJECT_NAME}-metad, -storaged and -graphd
export NEBULA_PROJECT_NAME=${NEBULA_PROJECT_NAME:-snb-interactive-nebulagraph}
export NEBULA_COMPOSE_FILE=`pwd`/docker-compose.yaml
export NEBULA_NETWORK=${NEBULA_PROJECT_NAME}-net
export NEBULA_VERSION=${NEBULA_VERSION:-v3.8.0}
export NEBULA_CONSOLE_IMAGE=${NEBULA_CONSOLE_IMAGE:-vesoft/nebula-console:${NEBULA_VERSION}}

# The database files are stored on the host (bind mounts), not inside Docker, so they survive stopping and
# removing the containers. Only delete-database.sh deletes them.
export NEBULA_CONTAINER_ROOT=${NEBULA_CONTAINER_ROOT:-`pwd`/scratch}
export NEBULA_DATA_DIR=${NEBULA_CONTAINER_ROOT}/data
# The containers run as the host user (the images default to root), so the files in NEBULA_DATA_DIR
# belong to you and can be deleted without sudo.
export NEBULA_DOCKER_USER="$(id -u):$(id -g)"

# Port of graphd (the query service) on the host. The LDBC driver connects here.
export NEBULA_PORT=${NEBULA_PORT:-9669}
# Authentication is disabled in the images (enable_authorize=false), so any password is accepted
export NEBULA_USER=${NEBULA_USER:-root}
export NEBULA_PASSWORD=${NEBULA_PASSWORD:-nebula}

# Graph space (database) that holds the LDBC graph
export NEBULA_SPACE=${NEBULA_SPACE:-ldbc_snb}
# Number of partitions of the graph space; cannot be changed without recreating the space and reloading.
# NebulaGraph's docs suggest 2 x the number of disks for HDDs (20 x for SSDs); 2 also comes closest to the other
# implementations, which keep the graph in a single store.
export NEBULA_PARTITIONS=${NEBULA_PARTITIONS:-2}

# RocksDB block cache of storaged in MB. The image default is only 4 MB; set this to fit the VM.
export NEBULA_ROCKSDB_BLOCK_CACHE=${NEBULA_ROCKSDB_BLOCK_CACHE:-32768}
# Memory limit of the graphd container. graphd's memory tracker reads this limit and cancels a query with a memory
# error once graphd would use more than 80 % of it. Without a limit the tracker cannot work, and one runaway query
# used 224 GiB of the VM's memory during testing.
# graphd may use at most 256 GiB of the VM's 376 GiB; queries are cancelled at about 205 GiB (80 %). The other 20 % are
# for graphd's memory that the tracker does not count, so a large query fails with an error instead of the kernel
# killing graphd for exceeding the container limit.
export NEBULA_GRAPHD_MEMORY=${NEBULA_GRAPHD_MEMORY:-246g}
# Timeout of one RPC from graphd to storaged in ms (image default 60000). Raise it if large complex queries time out.
export NEBULA_STORAGE_CLIENT_TIMEOUT_MS=${NEBULA_STORAGE_CLIENT_TIMEOUT_MS:-600000}
# how long start.sh waits for the services before giving up, in seconds
export NEBULA_STARTUP_TIMEOUT=${NEBULA_STARTUP_TIMEOUT:-300}

# Data loading (scripts/load-data.sh). NEBULA_CSV_DIR is set by use-datagen-data-set.sh.
# encode-csv.py writes the CSV files with encoded VIDs here; they are kept and reused for the same data set,
# and replaced when another data set is loaded. delete-database.sh does not remove them.
export NEBULA_ENCODED_CSV_DIR=${NEBULA_CONTAINER_ROOT}/csv
export NEBULA_CSV_MOUNT=/data/csv
export NEBULA_IMPORTER_IMAGE=${NEBULA_IMPORTER_IMAGE:-vesoft/nebula-importer:v4.1.0}

# a copy of NEBULA_DATA_DIR, made by backup-database.sh and copied back by restore-database.sh
export NEBULA_BACKUP_DIR=${NEBULA_CONTAINER_ROOT}/backup-data
