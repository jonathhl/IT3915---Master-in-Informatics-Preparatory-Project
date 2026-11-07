#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

# the services must not be running while their files are deleted
docker compose --file ${NEBULA_COMPOSE_FILE} down --timeout 0 > /dev/null 2>&1 || true
echo "NebulaGraph containers removed."

rm -rf ${NEBULA_DATA_DIR}
echo "Data directory ${NEBULA_DATA_DIR} removed."
