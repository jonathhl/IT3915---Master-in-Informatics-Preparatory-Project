#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

run_gsql ${TIGERGRAPH_DDL_MOUNT}/schema-nodes.gsql
run_gsql ${TIGERGRAPH_DDL_MOUNT}/schema-edges.gsql
run_gsql ${TIGERGRAPH_DDL_MOUNT}/schema-graph.gsql