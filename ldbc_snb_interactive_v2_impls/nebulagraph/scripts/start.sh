#!/usr/bin/env bash

set -eu
set -o pipefail

cd "$( cd "$( dirname "${BASH_SOURCE[0]:-${(%):-%x}}" )" >/dev/null 2>&1 && pwd )"
cd ..

. scripts/vars.sh

# created here, as the host user; if docker created them, they would belong to root
mkdir -p ${NEBULA_DATA_DIR}/meta ${NEBULA_DATA_DIR}/storage

# Containers that are already running with the same settings are left as they are.
# (No --wait: on a new database storaged only becomes healthy after ADD HOSTS below, so it would wait forever.)
echo "Starting NebulaGraph (metad, storaged, graphd) ..."
docker compose --file ${NEBULA_COMPOSE_FILE} up --detach --quiet-pull

# graphd is healthy once it accepts connections (see the health checks in docker-compose.yaml)
echo -n "Waiting for graphd ."
SECONDS=0
until [ "$(docker container inspect --format '{{.State.Health.Status}}' ${NEBULA_PROJECT_NAME}-graphd 2>/dev/null)" == "healthy" ]; do
    if [ ${SECONDS} -ge ${NEBULA_STARTUP_TIMEOUT} ]; then
        echo
        echo "graphd did not start within ${NEBULA_STARTUP_TIMEOUT} s. Last log lines:"
        docker compose --file ${NEBULA_COMPOSE_FILE} logs --tail 20
        exit 1
    fi
    echo -n " ."
    sleep 2
done
echo

# A new cluster does not use a storaged until it is registered with ADD HOSTS ("activating" it).
# The registration is stored by metad in NEBULA_DATA_DIR, so this is only needed once per database.
if ! scripts/console.sh -e 'SHOW HOSTS' 2>&1 | grep -q '"storaged"'; then
    scripts/console.sh -e 'ADD HOSTS "storaged":9779' > /dev/null
    echo "Registered storaged with metad (ADD HOSTS)."
fi

# storaged reports to metad with a heartbeat (every 10 s), so it can take a moment until it is ONLINE
echo -n "Waiting for storaged to be ONLINE ."
SECONDS=0
until scripts/console.sh -e 'SHOW HOSTS' 2>&1 | grep '"storaged"' | grep -q 'ONLINE'; do
    if [ ${SECONDS} -ge ${NEBULA_STARTUP_TIMEOUT} ]; then
        echo
        echo "storaged did not come ONLINE within ${NEBULA_STARTUP_TIMEOUT} s:"
        scripts/console.sh -e 'SHOW HOSTS'
        exit 1
    fi
    echo -n " ."
    sleep 2
done
echo
echo "Database started."
