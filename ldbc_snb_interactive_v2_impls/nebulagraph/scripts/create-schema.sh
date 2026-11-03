#!/usr/bin/env bash

# Creates the graph space and the schema (ddl/schema.ngql). The database must be running (scripts/start.sh).

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

# The console prints errors as "[ERROR (code)]: ..." but does not always exit with an error code,
# so the output is checked as well.
run() {
    local output
    output=$(scripts/console.sh "$@" 2>&1) || { echo "${output}"; exit 1; }
    if echo "${output}" | grep -q '\[ERROR'; then
        echo "${output}" | grep '\[ERROR'
        exit 1
    fi
}

if scripts/console.sh -e 'SHOW SPACES' 2>&1 | grep -q "\"${NEBULA_SPACE}\""; then
    echo "Graph space ${NEBULA_SPACE} already exists, nothing to do (scripts/delete-database.sh removes it)."
    exit 0
fi

# partition_num and vid_type cannot be changed after the space is created (see vars.sh)
run -e "CREATE SPACE ${NEBULA_SPACE} (partition_num=${NEBULA_PARTITIONS}, replica_factor=1, vid_type=INT64)"

# Schema changes are applied asynchronously: graphd and storaged learn about them with their next heartbeat to metad
# (every 10 s). The space can only be used once graphd knows it.
echo -n "Waiting for graph space ${NEBULA_SPACE} ."
while scripts/console.sh -e "USE ${NEBULA_SPACE}" 2>&1 | grep -q '\[ERROR'; do
    echo -n " ."
    sleep 2
done
echo

# The console runs a file line by line, one statement per line, and reports comment lines as errors.
# ddl/schema.ngql is written with comments and multi-line statements for readability, so a copy is run with
# the comments removed and each statement on one line. It does not name the space, so "USE <space>;" is added.
SCHEMA_FILE=${NEBULA_CONTAINER_ROOT}/schema.ngql
mkdir -p ${NEBULA_CONTAINER_ROOT}
{
    echo "USE ${NEBULA_SPACE};"
    sed -e 's|//.*$||' ddl/schema.ngql | tr '\n' ' ' | sed -e 's/;[[:space:]]*/;\n/g' | sed -e 's/[[:space:]]\+/ /g' -e 's/^ //' | grep -v '^$'
} > ${SCHEMA_FILE}
run -f ${SCHEMA_FILE}
rm ${SCHEMA_FILE}

# NebulaGraph's docs advise waiting two heartbeat cycles after changing the schema before writing data,
# otherwise inserts can fail because storaged does not know the new tags and edge types yet.
echo "Waiting 20 s until all services know the new schema ..."
sleep 20

echo "Schema created in graph space ${NEBULA_SPACE}:"
scripts/console.sh -e "USE ${NEBULA_SPACE}; SHOW TAGS; SHOW EDGES; SHOW TAG INDEXES" 2>&1 | grep -E '^\|' || true
