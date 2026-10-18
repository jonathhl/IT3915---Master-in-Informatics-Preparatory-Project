#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

tg_gsql -g ${TIGERGRAPH_GRAPH_NAME} "DROP JOB load_vertices" > /dev/null 2>&1 || true
tg_gsql -g ${TIGERGRAPH_GRAPH_NAME} "DROP JOB load_edges" > /dev/null 2>&1 || true

run_gsql -g ${TIGERGRAPH_GRAPH_NAME} ${TIGERGRAPH_DDL_MOUNT}/load.gsql

tg_gsql -g ${TIGERGRAPH_GRAPH_NAME} "RUN LOADING JOB load_vertices"
tg_gsql -g ${TIGERGRAPH_GRAPH_NAME} "RUN LOADING JOB load_edges"