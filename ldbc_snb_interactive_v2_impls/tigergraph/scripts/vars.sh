cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

export TIGERGRAPH_CONTAINER_NAME=${TIGERGRAPH_CONTAINER_NAME:-snb-interactive-tigergraph}
export TIGERGRAPH_CONTAINER_ROOT=`pwd`/scratch
export TIGERGRAPH_HOME=/home/tigergraph/tigergraph
export TIGERGRAPH_USER_HOME=/home/tigergraph
export TIGERGRAPH_DATA_DIR=${TIGERGRAPH_CONTAINER_ROOT}/home
export TIGERGRAPH_BACKUP_DIR=${TIGERGRAPH_CONTAINER_ROOT}/backup-data
export TIGERGRAPH_BACKUP_MOUNT=/home/tigergraph/backup-data
export TIGERGRAPH_VERSION=${TIGERGRAPH_VERSION:-4.2.5}
export TIGERGRAPH_IMAGE=${TIGERGRAPH_IMAGE:-tigergraph/community:${TIGERGRAPH_VERSION}}
export TIGERGRAPH_DOCKER_PLATFORM_FLAG="--platform linux/amd64"
export TIGERGRAPH_DDL_DIR=`pwd`/ddl
export TIGERGRAPH_CSV_MOUNT=/home/tigergraph/csv
export TIGERGRAPH_DDL_MOUNT=/home/tigergraph/ddl
export TIGERGRAPH_GRAPH_NAME=ldbc_snb_tigergraph
export TIGERGRAPH_QUERIES_DIR=`pwd`/queries
export TIGERGRAPH_QUERIES_MOUNT=/home/tigergraph/queries

tg_gadmin() {
    docker exec --user tigergraph ${TIGERGRAPH_CONTAINER_NAME} ${TIGERGRAPH_HOME}/app/cmd/gadmin "$@"
}

tg_root() {
    docker exec --user root ${TIGERGRAPH_CONTAINER_NAME} bash -c "set -eu; $1"
}

tg_gsql() {
    docker exec --user tigergraph ${TIGERGRAPH_CONTAINER_NAME} ${TIGERGRAPH_HOME}/app/cmd/gsql "$@"
}

run_gsql() {
    local output
    output=$(tg_gsql "$@" 2>&1) || { echo "${output}"; return 1; }
    echo "${output}"
    if echo "${output}" | grep -qiE "error|failed"; then
        return 1
    fi
}