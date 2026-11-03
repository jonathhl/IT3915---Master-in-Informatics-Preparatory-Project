#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

# The containers hold no data (that is in NEBULA_DATA_DIR on the host), so they are removed and start.sh always
# creates new ones with the current settings from vars.sh.
# --timeout: give storaged time to flush RocksDB cleanly before it is killed
docker compose --file ${NEBULA_COMPOSE_FILE} down --timeout 60
echo "NebulaGraph stopped."
