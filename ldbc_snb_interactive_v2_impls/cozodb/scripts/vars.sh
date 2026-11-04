cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

export COZODB_CONTAINER_NAME=${COZODB_CONTAINER_NAME:-snb-interactive-cozodb}
export COZODB_VERSION=${COZODB_VERSION:-0.7.6}
export COZODB_IMAGE=${COZODB_IMAGE:-snb-cozodb:${COZODB_VERSION}}
export COZODB_PORT=${COZODB_PORT:-9070}
export COZODB_CONTAINER_ROOT=`pwd`/scratch
export COZODB_DATA_DIR=${COZODB_CONTAINER_ROOT}/data
export COZODB_BACKUP_DIR=${COZODB_CONTAINER_ROOT}/backup-data
export COZODB_DATA_MOUNT=/data
export COZODB_CSV_MOUNT=/csv
export COZODB_DDL_DIR=`pwd`/ddl

# Runs the CozoScript read from stdin, with an optional JSON object of parameters as $1.
# Prints the JSON response, or the error and returns 1 if Cozo reports "ok": false
cozo_query() {
    docker exec -i ${COZODB_CONTAINER_NAME} cozo-query.sh "$@"
}

cozo_query_file() {
    local file=$1
    shift
    cozo_query "$@" < "${file}"
}
