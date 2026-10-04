cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

export TIGERGRAPH_CONTAINER_NAME=${TIGERGRAPH_CONTAINER_NAME:-snb-interactive-tigergraph}
export TIGERGRAPH_CONTAINER_ROOT=`pwd`/scratch
export TIGERGRAPH_HOME=/home/tigergraph/tigergraph
export TIGERGRAPH_BACKUP_VOLUME=${TIGERGRAPH_BACKUP_VOLUME:-snb-interactive-tigergraph-backup}
export TIGERGRAPH_BACKUP_MOUNT=/home/tigergraph/backup-data
export TIGERGRAPH_VERSION=${TIGERGRAPH_VERSION:-4.2.0}
export TIGERGRAPH_IMAGE=${TIGERGRAPH_IMAGE:-tigergraph/community:${TIGERGRAPH_VERSION}}
export TIGERGRAPH_DOCKER_PLATFORM_FLAG="--platform linux/amd64"
export TIGERGRAPH_DDL_DIR=`pwd`/ddl
export TIGERGRAPH_CSV_MOUNT=/home/tigergraph/csv
export TIGERGRAPH_DDL_MOUNT=/home/tigergraph/ddl


tg_gadmin() {
    docker exec --user tigergraph ${TIGERGRAPH_CONTAINER_NAME} ${TIGERGRAPH_HOME}/app/cmd/gadmin "$@"
}

tg_root() {
    docker exec --user root ${TIGERGRAPH_CONTAINER_NAME} bash -c "set -eu; $1"
}

tg_gsql() {
    docker exec --user tigergraph ${TIGERGRAPH_CONTAINER_NAME} ${TIGERGRAPH_HOME}/app/cmd/gsql "$@"
}
