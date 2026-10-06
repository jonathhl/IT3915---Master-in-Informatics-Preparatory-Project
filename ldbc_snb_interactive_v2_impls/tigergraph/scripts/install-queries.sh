#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

tg_gsql -g ${TIGERGRAPH_GRAPH_NAME} "DROP QUERY ALL" > /dev/null 2>&1 || true

for QUERY_FILE in ${TIGERGRAPH_QUERIES_DIR}/*.gsql; do
    echo "Creating query from $(basename ${QUERY_FILE})"
    run_gsql -g ${TIGERGRAPH_GRAPH_NAME} ${TIGERGRAPH_QUERIES_MOUNT}/$(basename ${QUERY_FILE})
done

echo "Installing queries (this can take several minutes)"
run_gsql -g ${TIGERGRAPH_GRAPH_NAME} "INSTALL QUERY ALL"
echo "Queries installed."