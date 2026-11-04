#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

# Runs after load-data.sh: Cozo fills an index from the existing rows when it is created,
# which is faster than maintaining every index during the bulk load
echo "Running ddl/indices.cozo"
cozo_query_file ${COZODB_DDL_DIR}/indices.cozo > /dev/null
