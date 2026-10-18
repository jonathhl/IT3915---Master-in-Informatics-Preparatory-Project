#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

tg_gsql -g ${TIGERGRAPH_GRAPH_NAME} "DROP QUERY ALL" > /dev/null 2>&1 || true

# Create every query before failing, so one run reports all syntax errors
FAILED_QUERIES=()
for QUERY_FILE in ${TIGERGRAPH_QUERIES_DIR}/*.gsql; do
    echo "Creating query from $(basename ${QUERY_FILE})"
    run_gsql -g ${TIGERGRAPH_GRAPH_NAME} ${TIGERGRAPH_QUERIES_MOUNT}/$(basename ${QUERY_FILE}) \
        || FAILED_QUERIES+=("$(basename ${QUERY_FILE})")
done

if [ "${#FAILED_QUERIES[@]}" -ne 0 ]; then
    echo "${#FAILED_QUERIES[@]} query file(s) failed to create:"
    printf '  %s\n' "${FAILED_QUERIES[@]}"
    exit 1
fi

echo "Installing queries (this can take several minutes)"
# Not run_gsql: that holds all output back until the install finishes, so progress is streamed here instead
INSTALL_LOG=$(mktemp)
tg_gsql -g ${TIGERGRAPH_GRAPH_NAME} "INSTALL QUERY ALL" 2>&1 | tee "${INSTALL_LOG}"
# Success is read from the summary line, as it always contains the word "failed" (e.g. "failed: 0")
if ! grep -qE "Query installation summary.*failed: 0\." "${INSTALL_LOG}"; then
    echo "Query installation did not report 'failed: 0', see the output above."
    rm -f "${INSTALL_LOG}"
    exit 1
fi
rm -f "${INSTALL_LOG}"
echo "Queries installed."