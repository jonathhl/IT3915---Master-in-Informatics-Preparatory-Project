#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

# Each file is sent as one script, so a file with several statements wraps each in { } (a chained script)
for DDL_FILE in schema-nodes schema-edges indices; do
    echo "Running ddl/${DDL_FILE}.cozo"
    cozo_query_file ${COZODB_DDL_DIR}/${DDL_FILE}.cozo > /dev/null
done
